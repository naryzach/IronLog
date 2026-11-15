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

    @Test fun `warmup matches previous warmup and working set matches previous working set`() {
        val previous = listOf(
            set(0, 20.0, 10, type = SetType.WARMUP, done = true),
            set(1, 40.0, 8, type = SetType.WARMUP, done = true),
            set(2, 80.0, 5, type = SetType.NORMAL, done = true),
            set(3, 85.0, 5, type = SetType.NORMAL, done = true),
        )
        // Today has 1 warmup and 2 working sets
        val sets = listOf(
            set(0, type = SetType.WARMUP),
            set(1, type = SetType.NORMAL),
            set(2, type = SetType.NORMAL),
        )

        // Warmup 0 matches previous warmup 0 (20kg x 10)
        val prevWarmup = SetFill.previousSet(0, sets, previous)
        assertEquals(20.0, prevWarmup!!.weightKg, 0.0)
        assertEquals(10, prevWarmup.reps)
        assertEquals(20.0, SetFill.placeholder(0, sets, previous)!!.weightKg, 0.0)

        // Working set 0 (at index 1) matches previous working set 0 (80kg x 5), NOT previous warmup!
        val prevWork1 = SetFill.previousSet(1, sets, previous)
        assertEquals(80.0, prevWork1!!.weightKg, 0.0)
        assertEquals(5, prevWork1.reps)
        assertEquals(80.0, SetFill.placeholder(1, sets, previous)!!.weightKg, 0.0)

        // Working set 1 (at index 2) matches previous working set 1 (85kg x 5)
        val prevWork2 = SetFill.previousSet(2, sets, previous)
        assertEquals(85.0, prevWork2!!.weightKg, 0.0)
        assertEquals(5, prevWork2.reps)
    }

    @Test fun `when no warmups were done previously warmup is blank and first working set matches first previous working set`() {
        // Last time had only working sets (no warmups)
        val previous = listOf(
            set(0, 100.0, 5, type = SetType.NORMAL, done = true),
            set(1, 100.0, 5, type = SetType.NORMAL, done = true),
        )
        // Today has a warmup added before the working sets
        val sets = listOf(
            set(0, type = SetType.WARMUP),
            set(1, type = SetType.NORMAL),
            set(2, type = SetType.NORMAL),
        )

        // Warmup set has NO previous warmup -> must be null (blank) and placeholder null
        assertNull(SetFill.previousSet(0, sets, previous))
        assertNull(SetFill.placeholder(0, sets, previous))

        // First working set (index 1) matches first previous working set (100kg x 5)
        val prevWork1 = SetFill.previousSet(1, sets, previous)
        assertEquals(100.0, prevWork1!!.weightKg, 0.0)
        assertEquals(5, prevWork1.reps)
        assertEquals(100.0, SetFill.placeholder(1, sets, previous)!!.weightKg, 0.0)
    }

    @Test fun `extra warmup beyond previous warmup count does not suggest working set numbers`() {
        val previous = listOf(
            set(0, 20.0, 10, type = SetType.WARMUP, done = true),
            set(1, 100.0, 5, type = SetType.NORMAL, done = true),
        )
        // Today has 2 warmups
        val sets = listOf(
            set(0, 20.0, 10, type = SetType.WARMUP, done = true),
            set(1, type = SetType.WARMUP),
            set(2, type = SetType.NORMAL),
        )

        // Second warmup has no exact previous warmup, but falls back to earlier warmup in today's session
        assertNull(SetFill.previousSet(1, sets, previous))
        val ph = SetFill.placeholder(1, sets, previous)
        assertEquals(20.0, ph!!.weightKg, 0.0) // from earlier warmup, NOT 100kg working set!
    }

    @Test fun `drop sets and failure sets match corresponding previous type or last working set`() {
        val previous = listOf(
            set(0, 80.0, 10, type = SetType.NORMAL, done = true),
            set(1, 60.0, 12, type = SetType.DROP, done = true),
            set(2, 50.0, 15, type = SetType.FAILURE, done = true),
        )
        val sets = listOf(
            set(0, type = SetType.NORMAL),
            set(1, type = SetType.DROP),
            set(2, type = SetType.FAILURE),
        )
        assertEquals(60.0, SetFill.previousSet(1, sets, previous)!!.weightKg, 0.0)
        assertEquals(50.0, SetFill.previousSet(2, sets, previous)!!.weightKg, 0.0)
    }
}
