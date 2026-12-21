package com.naryzach.ironlog

import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.domain.StepSizes
import org.junit.Assert.assertEquals
import org.junit.Test

class StepSizesTest {
    @Test fun `defaults go from coarse to fine in each unit`() {
        assertEquals(listOf(5.0, 2.5, 1.0), StepSizes.defaultWeight(WeightUnit.LB))
        assertEquals(listOf(2.5, 1.25, 0.5), StepSizes.defaultWeight(WeightUnit.KG))
        assertEquals(listOf(5, 1), StepSizes.defaultSeconds)
    }

    @Test fun `typed weights are cleaned up`() {
        // blanks and junk drop out, repeats collapse, order is kept, never more than three
        assertEquals(listOf(10.0, 2.5, 1.25), StepSizes.cleanWeight(listOf(10.0, null, 2.5, 2.5, 0.0, -1.0, 1.25, 7.0), WeightUnit.LB))
        // two decimals
        assertEquals(listOf(1.26), StepSizes.cleanWeight(listOf(1.2599), WeightUnit.KG))
        // nothing usable: back to the defaults, never an empty list
        assertEquals(StepSizes.defaultWeight(WeightUnit.LB), StepSizes.cleanWeight(listOf(null, 0.0, 500.0), WeightUnit.LB))
    }

    @Test fun `typed seconds are cleaned up`() {
        assertEquals(listOf(10, 2), StepSizes.cleanSeconds(listOf(10, null, 10, 0, 2)))
        assertEquals(StepSizes.defaultSeconds, StepSizes.cleanSeconds(listOf(null, 0, 9999)))
    }

    @Test fun `steps survive being saved and read back`() {
        val w = listOf(5.0, 2.5, 1.25)
        assertEquals(w, StepSizes.decodeWeight(StepSizes.encodeWeight(w)))
        val s = listOf(10, 1)
        assertEquals(s, StepSizes.decodeSeconds(StepSizes.encodeSeconds(s)))
        // garbage reads as nothing, so the caller falls back to its defaults
        assertEquals(emptyList<Double>(), StepSizes.decodeWeight("abc;;-3"))
        assertEquals(emptyList<Int>(), StepSizes.decodeSeconds(""))
    }

    @Test fun `labels read as plain numbers`() {
        assertEquals("5", StepSizes.label(5.0))
        assertEquals("2.5", StepSizes.label(2.5))
        assertEquals("1.25", StepSizes.label(1.25))
        assertEquals("0.5", StepSizes.label(0.5))
    }

    @Test fun `cycling wraps around and copes with an empty list`() {
        assertEquals(1, StepSizes.next(0, 3))
        assertEquals(0, StepSizes.next(2, 3))
        assertEquals(0, StepSizes.next(0, 1))
        assertEquals(0, StepSizes.next(5, 0))
    }
}
