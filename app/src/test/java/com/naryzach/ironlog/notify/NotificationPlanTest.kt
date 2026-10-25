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

    // ---- the elapsed time: whole minutes, so the notification is not re-posted every second ----

    @Test fun `elapsed time is shown in whole minutes, then hours and minutes`() {
        assertEquals("0m", NotificationPlanner.elapsedLabel(0))
        assertEquals("0m", NotificationPlanner.elapsedLabel(59_999))
        assertEquals("1m", NotificationPlanner.elapsedLabel(60_000))
        assertEquals("34m", NotificationPlanner.elapsedLabel(34 * 60_000L + 12_345))
        assertEquals("59m", NotificationPlanner.elapsedLabel(59 * 60_000L + 59_999))
        assertEquals("1h 0m", NotificationPlanner.elapsedLabel(60 * 60_000L))
        assertEquals("1h 5m", NotificationPlanner.elapsedLabel(65 * 60_000L))
        assertEquals("12h 0m", NotificationPlanner.elapsedLabel(12 * 60 * 60_000L))
    }

    @Test fun `a start time in the future never gives a negative or odd label`() {
        assertEquals("0m", NotificationPlanner.elapsedLabel(-5_000))
        assertEquals(60_000L, NotificationPlanner.millisToNextMinute(-5_000))
    }

    @Test fun `the next refresh is due exactly when the label changes`() {
        for (elapsed in listOf(0L, 1L, 30_000L, 59_999L, 60_000L, 61_000L, 34 * 60_000L + 12_345, 3_599_999L)) {
            val wait = NotificationPlanner.millisToNextMinute(elapsed)
            assertTrue("wait $wait out of range for $elapsed", wait in 1L..60_000L)
            assertEquals("label must not change before the wait is over", NotificationPlanner.elapsedLabel(elapsed), NotificationPlanner.elapsedLabel(elapsed + wait - 1))
            assertTrue("label must change when the wait is over", NotificationPlanner.elapsedLabel(elapsed) != NotificationPlanner.elapsedLabel(elapsed + wait))
        }
    }

    @Test fun `the label goes into the expanded title and never the collapsed lines`() {
        val p = NotificationPlanner.plan("Push", NotificationPlanner.elapsedLabel(34 * 60_000L), next, null, true)
        assertEquals("Push · 34m", p.bigTitle)
        assertFalse(p.title.contains("34m"))
        assertFalse(p.text.contains("34m"))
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
