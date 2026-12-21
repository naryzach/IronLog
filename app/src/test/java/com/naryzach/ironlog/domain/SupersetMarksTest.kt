package com.naryzach.ironlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SupersetMarksTest {
    private val none: String? = null

    @Test fun everyMemberGetsItsPositionAndTheSupersetsSize() {
        val marks = SupersetMarks.of(listOf(none, "a", "a", "a", none))
        assertNull(marks[0])
        assertEquals(SupersetMark(1, 3, 0), marks[1])
        assertEquals(SupersetMark(2, 3, 0), marks[2])
        assertEquals(SupersetMark(3, 3, 0), marks[3])
        assertNull(marks[4])
    }

    @Test fun supersetsTakeTheColorsInOrder() {
        val marks = SupersetMarks.of(listOf("a", "a", none, "b", "b", "c", "c"))
        assertEquals(listOf(0, 0, null, 1, 1, 2, 2), marks.map { it?.slot })
    }

    @Test fun twoSupersetsBackToBackNeverShareAColor() {
        // 20 supersets in a row (the colors wrap around): every neighbor pair still differs
        val ids = (0 until 20).flatMap { n -> listOf("s$n", "s$n") }
        val marks = SupersetMarks.of(ids)
        for (n in 0 until 19) assertNotEquals(marks[n * 2]!!.slot, marks[n * 2 + 2]!!.slot)
        assertEquals(0, marks[SupersetMarks.SLOTS * 2]!!.slot)
    }

    @Test fun aLeftoverIdOnALoneExerciseIsNotMarked() {
        val marks = SupersetMarks.of(listOf("a", none, "a", "b", "b"))
        assertEquals(listOf(null, null, null, 0, 0), marks.map { it?.slot })
    }

    @Test fun anEmptyListHasNoMarks() {
        assertEquals(emptyList<SupersetMark?>(), SupersetMarks.of(emptyList()))
    }
}
