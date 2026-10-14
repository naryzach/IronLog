package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.TrackType
import com.naryzach.ironlog.data.db.SetEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SetFillTest {
    private fun set(i: Int, kg: Double = 0.0, reps: Int = 0, sec: Int = 0, type: SetType = SetType.NORMAL, done: Boolean = false) =
        SetEntity("s$i", "e", i, kg, reps, sec, type = type, completed = done)

    @Test fun `a blank set suggests the same numbered set from last time`() {
        val previous = listOf(set(0, 60.0, 8, done = true), set(1, 65.0, 6, done = true))
        val sets = listOf(set(0), set(1))
        assertEquals(60.0, SetFill.placeholder(0, sets, previous)!!.weightKg, 0.0)
        assertEquals(6, SetFill.placeholder(1, sets, previous)!!.reps)
    }

    @Test fun `more sets than last time reuse last times final set`() {
        val previous = listOf(set(0, 60.0, 8, done = true), set(1, 65.0, 6, done = true))
        val sets = listOf(set(0), set(1), set(2))
        assertEquals(65.0, SetFill.placeholder(2, sets, previous)!!.weightKg, 0.0)
    }

    @Test fun `no history falls back to the set before in this workout`() {
        val sets = listOf(set(0, 100.0, 5, done = true), set(1), set(2))
        assertEquals(100.0, SetFill.placeholder(1, sets, emptyList())!!.weightKg, 0.0)
        assertEquals(5, SetFill.placeholder(2, sets, emptyList())!!.reps)
    }

    @Test fun `a first set with no history suggests nothing`() {
        assertNull(SetFill.placeholder(0, listOf(set(0)), emptyList()))
    }

    @Test fun `a warm-up is not suggested to a working set`() {
        val sets = listOf(set(0, 20.0, 10, type = SetType.WARMUP, done = true), set(1))
        assertNull(SetFill.placeholder(1, sets, emptyList()))
    }

    @Test fun `ticking fills only what is empty`() {
        val suggestion = set(0, 60.0, 8)
        val typedWeight = SetFill.fill(set(0, kg = 70.0), suggestion, TrackType.WEIGHT_REPS)
        assertEquals(70.0, typedWeight.weightKg, 0.0)
        assertEquals(8, typedWeight.reps)
        val typedReps = SetFill.fill(set(0, reps = 5), suggestion, TrackType.WEIGHT_REPS)
        assertEquals(60.0, typedReps.weightKg, 0.0)
        assertEquals(5, typedReps.reps)
        val blank = SetFill.fill(set(0), suggestion, TrackType.WEIGHT_REPS)
        assertEquals(60.0, blank.weightKg, 0.0)
        assertEquals(8, blank.reps)
    }

    @Test fun `bodyweight and timed sets take the right fields`() {
        // added weight on a bodyweight move is suggested like any other weight
        assertEquals(10.0, SetFill.fill(set(0), set(0, 10.0, 8), TrackType.BODYWEIGHT_REPS).weightKg, 0.0)
        assertEquals(0.0, SetFill.fill(set(0), set(0, 0.0, 8), TrackType.BODYWEIGHT_REPS).weightKg, 0.0)
        val timed = SetFill.fill(set(0), set(0, sec = 45), TrackType.DURATION)
        assertEquals(45, timed.durationSec)
        assertEquals(0, timed.reps)
        assertEquals(30, SetFill.fill(set(0, sec = 30), set(0, sec = 45), TrackType.DURATION).durationSec)
    }

    @Test fun `nothing to fill from leaves the set alone`() {
        val s = set(0, reps = 3)
        assertEquals(s, SetFill.fill(s, null, TrackType.WEIGHT_REPS))
    }

    @Test fun `blank means no weight, reps or seconds`() {
        assertTrue(SetFill.isBlank(set(0)))
        assertFalse(SetFill.isBlank(set(0, reps = 1)))
        assertFalse(SetFill.isBlank(set(0, sec = 20)))
        assertFalse(SetFill.isBlank(set(0, kg = 5.0)))
    }
}
