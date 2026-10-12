package com.ryang.ironlog.notify

import com.ryang.ironlog.data.db.SetEntity
import com.ryang.ironlog.data.db.WorkoutExerciseEntity
import com.ryang.ironlog.data.db.WorkoutExerciseFull
import com.ryang.ironlog.domain.WorkoutProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationPlanTest {
    private val next = UpNext("Bench Press", "Dumbbell", 2, 3, "75 lb × 10")

    @Test fun `while training it shows the workout and the next set, counting up from the start`() {
        val p = NotificationPlanner.plan("Push", startedAt = 1_000L, next = next, restEndsAt = null, showRest = true)
        assertEquals("Push", p.title)
        assertEquals("Bench Press (Dumbbell) · set 2 of 3 · 75 lb × 10", p.text)
        assertEquals(1_000L, p.chronometerMs)
        assertFalse(p.countDown)
        assertTrue(p.canCompleteSet)
        assertFalse(p.canSkipRest)
    }

    @Test fun `while resting it counts down to the end of the rest and offers to skip it`() {
        val p = NotificationPlanner.plan("Push", 1_000L, next, restEndsAt = 99_000L, showRest = true)
        assertEquals("Rest", p.title)
        assertEquals("Up next: Bench Press (Dumbbell) · set 2 of 3 · 75 lb × 10", p.text)
        assertEquals(99_000L, p.chronometerMs)
        assertTrue(p.countDown)
        assertTrue(p.canSkipRest)
        assertTrue(p.canCompleteSet)
    }

    @Test fun `with the rest option off the rest is not shown`() {
        val p = NotificationPlanner.plan("Push", 1_000L, next, restEndsAt = 99_000L, showRest = false)
        assertEquals("Push", p.title)
        assertFalse(p.countDown)
        assertFalse(p.canSkipRest)
    }

    @Test fun `when every set is done there is nothing left to complete`() {
        val p = NotificationPlanner.plan("", 1_000L, null, null, true)
        assertEquals("Workout", p.title)
        assertTrue(p.text.startsWith("All sets done"))
        assertFalse(p.canCompleteSet)
    }

    @Test fun `a missing suggestion or equipment is simply left out`() {
        val p = NotificationPlanner.plan("Push", 0L, UpNext("Plank", null, 1, 1, null), null, true)
        assertEquals("Plank · set 1 of 1", p.text)
    }

    // ---- which set is "next" -------------------------------------------------------------

    private fun entry(id: String, pos: Int, group: String?, vararg done: Boolean) = WorkoutExerciseFull(
        WorkoutExerciseEntity(id, "w", "ex_$id", pos, supersetId = group),
        done.mapIndexed { i, d -> SetEntity("$id-$i", id, i, completed = d) },
    )

    @Test fun `next is the first open set of the first unfinished exercise`() {
        val entries = listOf(entry("a", 0, null, true, true), entry("b", 1, null, true, false, false))
        val n = WorkoutProgress.next(entries)!!
        assertEquals("b", n.entry.entry.id)
        assertEquals(1, n.index)
        assertEquals(3, n.setCount)
    }

    @Test fun `a superset alternates and a pinned exercise wins`() {
        val entries = listOf(entry("a", 0, "g", true, false), entry("b", 1, "g", false, false))
        assertEquals("b", WorkoutProgress.next(entries)!!.entry.entry.id) // a has done 1, b none
        assertEquals("a", WorkoutProgress.next(entries, pinnedId = "a")!!.entry.entry.id)
    }

    @Test fun `nothing is next when everything is done`() {
        assertNull(WorkoutProgress.next(listOf(entry("a", 0, null, true, true))))
    }
}
