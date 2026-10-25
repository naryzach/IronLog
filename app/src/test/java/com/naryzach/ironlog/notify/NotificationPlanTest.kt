package com.naryzach.ironlog.notify

import com.naryzach.ironlog.data.db.SetEntity
import com.naryzach.ironlog.data.db.WorkoutExerciseEntity
import com.naryzach.ironlog.data.db.WorkoutExerciseFull
import com.naryzach.ironlog.domain.WorkoutProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationPlanTest {
    private val next = UpNext("Bench Press", "Dumbbell", 2, 3, "75 lb × 10")

    @Test fun `collapsed is the exercise and its weight and reps with set in parentheticals`() {
        val p = NotificationPlanner.plan("Push", "00:25:00", next, restEndsAt = null, showRest = true)
        assertEquals("Bench Press", p.title)
        assertEquals("75 lb × 10 (set 2 of 3)", p.text)
        assertNull("no subText so collapsed notification never shows clock", p.subText)
        assertFalse("the text is a single line", p.text.contains('\n'))
        assertTrue(p.canCompleteSet)
        assertFalse(p.canSkipRest)
        assertNull("no clock while training", p.restEndsAt)
    }

    @Test fun `expanded names the workout with elapsed time and carries everything else without started timestamp`() {
        val p = NotificationPlanner.plan("Push", "00:25:00", next, null, true)
        assertEquals("Push · 00:25:00", p.bigTitle)
        assertNull(p.subText)
        assertEquals(listOf("Bench Press · Dumbbell", "75 lb × 10", "Set 2 of 3"), p.bigText.lines())
    }

    @Test fun `while resting the only clock is the rest countdown, and skipping is offered`() {
        val p = NotificationPlanner.plan("Push", "00:25:00", next, restEndsAt = 99_000L, showRest = true)
        assertEquals(99_000L, p.restEndsAt)
        assertTrue(p.canSkipRest)
        assertTrue(p.canCompleteSet)
        // collapsed looks the same as ever; expanded says it is a rest
        assertEquals("Bench Press", p.title)
        assertEquals("75 lb × 10 (set 2 of 3)", p.text)
        assertEquals("Resting - up next:", p.bigText.lines().first())
    }

    @Test fun `with the rest option off the rest is not shown at all`() {
        val p = NotificationPlanner.plan("Push", "00:25:00", next, restEndsAt = 99_000L, showRest = false)
        assertNull(p.restEndsAt)
        assertFalse(p.canSkipRest)
        assertFalse(p.bigText.contains("Resting"))
    }

    @Test fun `with nothing to suggest the collapsed line says which set is next in parentheticals`() {
        val p = NotificationPlanner.plan("Push", "00:25:00", UpNext("Plank", null, 1, 1, null), null, true)
        assertEquals("Plank", p.title)
        assertEquals("(set 1 of 1)", p.text)
        assertEquals(listOf("Plank", "Set 1 of 1"), p.bigText.lines())
    }

    @Test fun `when every set is done there is nothing left to complete`() {
        val p = NotificationPlanner.plan("", "00:25:00", null, null, true)
        assertEquals("All sets done", p.title)
        assertEquals("Tap to finish", p.text)
        assertEquals("Workout · 00:25:00", p.bigTitle)
        assertNull(p.subText)
        assertFalse(p.canCompleteSet)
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
