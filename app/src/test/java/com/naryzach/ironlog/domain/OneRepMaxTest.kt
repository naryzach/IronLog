package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.db.SetRecord
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OneRepMaxTest {
    private var saved = OneRmFormula.EPLEY

    @Before fun remember() { saved = OneRepMax.defaultFormula }
    @After fun restore() { OneRepMax.defaultFormula = saved }

    @Test fun `a single is its own max in every formula`() {
        for (f in OneRmFormula.entries) assertEquals(f.name, 100.0, OneRepMax.calculate(100.0, 1, f), 1e-9)
    }

    @Test fun `each formula gives its published value for 100 x 5`() {
        // reference values worked out independently from the formulas shown in the settings screen
        assertEquals(116.667, OneRepMax.calculate(100.0, 5, OneRmFormula.EPLEY), 0.001)
        assertEquals(112.5, OneRepMax.calculate(100.0, 5, OneRmFormula.BRZYCKI), 0.001)
        assertEquals(117.462, OneRepMax.calculate(100.0, 5, OneRmFormula.LOMBARDI), 0.001)
        assertEquals(119.011, OneRepMax.calculate(100.0, 5, OneRmFormula.MAYHEW), 0.001)
        assertEquals(112.5, OneRepMax.calculate(100.0, 5, OneRmFormula.OCONNER), 0.001)
        assertEquals(116.583, OneRepMax.calculate(100.0, 5, OneRmFormula.WATHAN), 0.001)
    }

    @Test fun `weight for reps undoes the estimate in every formula`() {
        for (f in OneRmFormula.entries) for (reps in 2..OneRepMax.MAX_RELIABLE_REPS) {
            val oneRm = OneRepMax.calculate(80.0, reps, f)
            assertEquals("${f.name} x $reps", 80.0, OneRepMax.weightForReps(oneRm, reps, f), 1e-9)
        }
    }

    @Test fun `more reps never lowers the estimate and it is never below the weight lifted`() {
        for (f in OneRmFormula.entries) {
            var previous = 0.0
            for (reps in 1..OneRepMax.MAX_RELIABLE_REPS) {
                val e = OneRepMax.calculate(100.0, reps, f)
                assertTrue("${f.name} x $reps went down ($e < $previous)", e >= previous)
                assertTrue("${f.name} x $reps below the weight lifted", e >= 100.0)
                previous = e
            }
        }
    }

    @Test fun `sets that cannot be estimated give null`() {
        assertNull(OneRepMax.estimate(0.0, 5))
        assertNull(OneRepMax.estimate(100.0, 0))
        assertNull(OneRepMax.estimate(100.0, OneRepMax.MAX_RELIABLE_REPS + 1))
        assertNotNull(OneRepMax.estimate(100.0, OneRepMax.MAX_RELIABLE_REPS))
    }

    @Test fun `the chosen default formula is used when none is passed`() {
        OneRepMax.defaultFormula = OneRmFormula.BRZYCKI
        assertEquals(112.5, OneRepMax.estimate(100.0, 5)!!, 0.001)
        assertEquals(OneRepMax.calculate(100.0, 5, OneRmFormula.BRZYCKI), OneRepMax.estimate(100.0, 5)!!, 1e-9)
        assertEquals(116.667, OneRepMax.estimate(100.0, 5, OneRmFormula.EPLEY)!!, 0.001)
    }

    private fun record(workout: String, day: Int, weightKg: Double, reps: Int) = SetRecord(
        setId = "$workout-set", workoutId = workout, exerciseId = "bench", date = day * 86_400_000L,
        weightKg = weightKg, reps = reps, durationSec = 0, type = SetType.NORMAL,
    )

    @Test fun `the chosen formula decides whether a lighter high-rep session is a record`() {
        // 100 x 10, then 90 x 15: Epley rates the second higher (135.0 vs 133.3) so it is a new estimated record;
        // Lombardi rates it lower (117.9 vs 125.9), so it is not
        val records = listOf(record("w1", 20_000, 100.0, 10), record("w2", 20_010, 90.0, 15))

        val epley = Analytics.personalRecordEvents(records, formula = OneRmFormula.EPLEY)
        assertEquals(1, epley.size)
        assertTrue(epley.single().e1rmPr)
        assertFalse(epley.single().weightPr)
        assertEquals(135.0, epley.single().e1rmKg!!, 1e-9)

        assertTrue(Analytics.personalRecordEvents(records, formula = OneRmFormula.LOMBARDI).isEmpty())
    }

    @Test fun `a heavier session is a weight record under every formula`() {
        val records = listOf(record("w1", 20_000, 100.0, 10), record("w2", 20_010, 110.0, 5))
        for (f in OneRmFormula.entries) {
            val events = Analytics.personalRecordEvents(records, formula = f)
            assertEquals(f.name, 1, events.size)
            assertTrue(f.name, events.single().weightPr)
            assertEquals(f.name, OneRepMax.estimate(110.0, 5, f)!!, events.single().e1rmKg!!, 1e-9)
        }
    }

    @Test fun `exercise stats report the set behind the best estimate using the chosen formula`() {
        val records = listOf(record("w1", 20_000, 100.0, 10), record("w2", 20_010, 90.0, 15))
        val epley = Analytics.exerciseStats(records, "bench", formula = OneRmFormula.EPLEY)
        assertEquals(135.0, epley.bestE1rmKg!!, 1e-9)
        assertEquals(90.0, epley.bestE1rmWeightKg, 1e-9)
        assertEquals(15, epley.bestE1rmReps)
        assertEquals("w2", epley.bestE1rmWorkoutId)

        val lombardi = Analytics.exerciseStats(records, "bench", formula = OneRmFormula.LOMBARDI)
        assertEquals(100.0, lombardi.bestE1rmWeightKg, 1e-9)
        assertEquals(10, lombardi.bestE1rmReps)
        assertEquals("w1", lombardi.bestE1rmWorkoutId)
        assertEquals(100.0, lombardi.heaviestKg, 1e-9)
    }
}
