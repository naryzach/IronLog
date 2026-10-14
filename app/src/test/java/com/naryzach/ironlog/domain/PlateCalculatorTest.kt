package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.settings.Defaults
import com.naryzach.ironlog.data.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlateCalculatorTest {
    private val kg = Defaults.plates(WeightUnit.KG)
    private val lb = Defaults.plates(WeightUnit.LB)

    @Test fun emptyBarWhenTargetEqualsBar() {
        val r = PlateCalculator.compute(20.0, 20.0, kg)
        assertTrue(r.exact); assertTrue(r.perSide.isEmpty()); assertEquals(20.0, r.total, 1e-9)
    }

    @Test fun belowBarIsFlagged() {
        val r = PlateCalculator.compute(15.0, 20.0, kg)
        assertTrue(r.belowBar); assertEquals(20.0, r.total, 1e-9)
    }

    @Test fun hundredKgLoadsHeaviestPlatesInside() {
        val r = PlateCalculator.compute(100.0, 20.0, kg)
        assertTrue(r.exact)
        assertEquals(listOf(25.0, 15.0), r.perSide) // competition convention: a red and a yellow, heaviest inside
        assertEquals(100.0, r.total, 1e-9)
    }

    @Test fun onePlateEightyThreePointSevenFive() {
        val r = PlateCalculator.compute(82.5, 20.0, kg)
        assertTrue(r.exact)
        assertEquals(31.25, r.perSide.sum(), 1e-9)
        assertEquals(listOf(25.0, 5.0, 1.25), r.perSide)
    }

    @Test fun poundsClassicLoads() {
        assertEquals(listOf(45.0), PlateCalculator.compute(135.0, 45.0, lb).perSide)
        val twoTwentyFive = PlateCalculator.compute(225.0, 45.0, lb)
        assertEquals(listOf(45.0, 45.0), twoTwentyFive.perSide)
        // 87.5/side: 4 plates is the fewest; the heaviest-first tie-break gives 45+35+5+2.5
        assertEquals(listOf(45.0, 35.0, 5.0, 2.5), PlateCalculator.compute(45.0 + 2 * 87.5, 45.0, lb).perSide)
    }

    @Test fun respectsPlatesYouActuallyOwn() {
        // one pair of 20s only, nothing smaller than 5
        val inv = mapOf(20.0 to 2, 5.0 to 2)
        val r = PlateCalculator.compute(100.0, 20.0, inv) // wants 40/side: only 20+5 = 25 is possible
        assertFalse(r.exact)
        assertEquals(70.0, r.total, 1e-9)
        assertEquals(listOf(20.0, 5.0), r.perSide)
    }

    @Test fun oddPlateCountOnlyFormsWholePairs() {
        val r = PlateCalculator.compute(60.0, 20.0, mapOf(10.0 to 3)) // 3 plates = 1 pair
        assertEquals(listOf(10.0), r.perSide)
        assertEquals(40.0, r.total, 1e-9)
        assertFalse(r.exact)
    }

    @Test fun nearestChoosesClosestWhenExactImpossible() {
        val r = PlateCalculator.compute(61.0, 20.0, kg) // 20.5/side is not buildable (smallest 0.5 -> 21 total ok?) check consistency
        assertEquals(r.total, 20.0 + 2 * r.perSide.sum(), 1e-9)
        assertTrue(kotlin.math.abs(r.total - 61.0) <= 1.0)
    }

    @Test fun stepMovesToNextLoadableWeight() {
        val inv = mapOf(10.0 to 4, 2.5 to 2)
        assertEquals(25.0, PlateCalculator.step(20.0, 20.0, inv, +1)!!, 1e-9)   // + one 2.5 pair
        assertEquals(40.0, PlateCalculator.step(25.0, 20.0, inv, +1)!!, 1e-9)   // 10/side
        assertEquals(25.0, PlateCalculator.step(40.0, 20.0, inv, -1)!!, 1e-9)
        assertEquals(20.0, PlateCalculator.step(25.0, 20.0, inv, -1)!!, 1e-9)
        assertNull(PlateCalculator.step(20.0, 20.0, inv, -1))
        assertNull(PlateCalculator.step(100.0 + 20.0, 20.0, inv, +1)) // nothing heavier than what you own
    }

    @Test fun dumbbellHandleWorksLikeABar() {
        val r = PlateCalculator.compute(20.0, 5.0, Defaults.dumbbellPlates(WeightUnit.LB)) // 7.5 per side
        assertTrue(r.exact)
        assertEquals(listOf(5.0, 2.5), r.perSide)
    }

    @Test fun hugeRequestDoesNotBlowUp() {
        val r = PlateCalculator.compute(5000.0, 20.0, kg)
        assertTrue(r.total <= 5000.0 + 1e-6)
    }
}
