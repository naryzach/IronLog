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
        // collapsed looks the same as ever; expanded says it is a rest, on a line of its own at the top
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

    // ---- a timed set's stopwatch: its count out of the time to beat stands in for the minutes ----

    @Test fun `the stopwatch reads as m ss out of the time to beat, or alone when there is none`() {
        assertEquals("0:23 / 1:00", NotificationPlanner.timerLabel(23, 60))
        assertEquals("0:00 / 0:45", NotificationPlanner.timerLabel(0, 45))
        assertEquals("1:05 / 1:00", NotificationPlanner.timerLabel(65, 60)) // past the aim, the clock keeps going
        assertEquals("0:07", NotificationPlanner.timerLabel(7, 0))
        assertEquals("59:59", NotificationPlanner.timerLabel(3599, 0))
        assertEquals("1:00:00", NotificationPlanner.timerLabel(3600, 0))
        assertEquals("0:00", NotificationPlanner.timerLabel(-3, 0))
    }

    private val plank = UpNext("Plank", null, 2, 3, "60s", timed = true)

    @Test fun `while a set is being timed its count takes the weight-and-reps line and the workout minutes stay in the title`() {
        val p = NotificationPlanner.plan("Push", "34m", plank, null, true, timer = "0:23 / 1:00")
        assertEquals("Push · 34m", p.bigTitle)
        assertEquals("Plank", p.title)
        assertEquals("0:23 / 1:00 (set 2 of 3)", p.text)
        assertEquals(listOf("Plank", "0:23 / 1:00", "Set 2 of 3"), p.bigText.lines())
        assertTrue(p.timing)
        assertFalse("already running, so no Start", p.canStartTimer)
        val after = NotificationPlanner.plan("Push", "34m", plank, null, true)
        assertEquals("60s (set 2 of 3)", after.text)
        assertFalse(after.timing)
    }

    @Test fun `a timed set offers to start its timer, a weighted one does not`() {
        assertTrue(NotificationPlanner.plan("Push", "34m", plank, null, true).canStartTimer)
        assertFalse(NotificationPlanner.plan("Push", "34m", next, null, true).canStartTimer)
        assertFalse(NotificationPlanner.plan("Push", "34m", null, null, true).canStartTimer)
    }

    @Test fun `while resting the countdown is on a line of its own at the top, and the collapsed line shows it too`() {
        val p = NotificationPlanner.plan("Push", "34m", next, restEndsAt = 99_000L, showRest = true, rest = "1:23")
        assertEquals("Rest 1:23 (set 2 of 3)", p.text)
        assertEquals("Push · 34m", p.bigTitle)
        assertEquals(listOf("Resting 1:23 - up next:", "Bench Press · Dumbbell", "75 lb × 10", "Set 2 of 3"), p.bigText.lines())
        assertEquals(99_000L, p.restEndsAt)
        assertTrue(p.canSkipRest)
    }

    @Test fun `starting or stopping a timer never moves the other lines of the expanded notification`() {
        for (up in listOf(plank, UpNext("Plank", null, 1, 1, null, timed = true))) {
            val idle = NotificationPlanner.plan("Push", "34m", up, null, true).bigText.lines()
            val timing = NotificationPlanner.plan("Push", "34m", up, null, true, timer = "0:23 / 1:00").bigText.lines()
            assertEquals(idle.size, timing.size)
            assertEquals(idle.first(), timing.first()) // the exercise stays on top...
            assertEquals(idle.last(), timing.last()) // ...and the set count at the bottom
        }
    }

    @Test fun `a timed set with nothing to suggest still has its middle line`() {
        val first = UpNext("Plank", null, 1, 1, null, timed = true)
        assertEquals(listOf("Plank", "Not timed yet", "Set 1 of 1"), NotificationPlanner.plan("Push", "34m", first, null, true).bigText.lines())
        assertEquals(listOf("Plank", "0:07", "Set 1 of 1"), NotificationPlanner.plan("Push", "34m", first, null, true, timer = "0:07").bigText.lines())
    }

    @Test fun `a stopwatch wins over a rest, and the rest line is gone when the setting hides it`() {
        val both = NotificationPlanner.plan("Push", "34m", plank, 99_000L, true, timer = "0:05", rest = "0:40")
        assertEquals("0:05 (set 2 of 3)", both.text)
        val hidden = NotificationPlanner.plan("Push", "34m", next, 99_000L, showRest = false, rest = "1:23")
        assertEquals("75 lb × 10 (set 2 of 3)", hidden.text)
        assertNull(hidden.restEndsAt)
    }

    @Test fun `with every set done a rest still shows its time`() {
        val p = NotificationPlanner.plan("Push", "34m", null, 99_000L, true, rest = "0:30")
        assertEquals("Rest 0:30 · tap to finish", p.text)
        assertEquals("Tap to finish", NotificationPlanner.plan("Push", "34m", null, null, true).text)
    }

    @Test fun `clocks read as m ss`() {
        assertEquals("1:23", NotificationPlanner.clockLabel(83))
        assertEquals("0:05", NotificationPlanner.clockLabel(5))
        assertEquals("0:00", NotificationPlanner.clockLabel(0))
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
