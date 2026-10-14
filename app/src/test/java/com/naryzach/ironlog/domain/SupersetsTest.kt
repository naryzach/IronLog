package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.db.SetEntity
import com.naryzach.ironlog.data.db.WorkoutExerciseEntity
import com.naryzach.ironlog.data.db.WorkoutExerciseFull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SupersetsTest {
    /** [done] of [total] sets ticked. */
    private fun entry(id: String, pos: Int, group: String?, total: Int = 3, done: Int = 0) = WorkoutExerciseFull(
        WorkoutExerciseEntity(id, "w", "ex_$id", pos, supersetId = group),
        (0 until total).map { SetEntity("$id-$it", id, it, completed = it < done) },
    )

    @Test fun `neighbours with the same id form a superset`() {
        val list = listOf(entry("a", 0, null), entry("b", 1, "g"), entry("c", 2, "g"), entry("d", 3, null))
        val runs = Supersets.runs(list)
        assertEquals(1, runs.size)
        assertEquals(listOf("b", "c"), runs[0].map { it.entry.id })
        assertEquals(listOf("b", "c"), Supersets.runOf(list, "c")!!.map { it.entry.id })
        assertNull(Supersets.runOf(list, "a"))
    }

    @Test fun `a lone member or separated members are not a superset`() {
        val lone = listOf(entry("a", 0, "g"), entry("b", 1, null))
        assertTrue(Supersets.runs(lone).isEmpty())
        assertEquals(listOf("a"), Supersets.orphans(lone).map { it.entry.id })

        val split = listOf(entry("a", 0, "g"), entry("b", 1, null), entry("c", 2, "g"))
        assertEquals(setOf("a", "c"), Supersets.orphans(split).map { it.entry.id }.toSet())
    }

    @Test fun `two different groups side by side stay separate`() {
        val list = listOf(entry("a", 0, "g1"), entry("b", 1, "g1"), entry("c", 2, "g2"), entry("d", 3, "g2"))
        assertEquals(2, Supersets.runs(list).size)
        assertTrue(Supersets.orphans(list).isEmpty())
    }

    @Test fun `the superset alternates between its exercises`() {
        fun nextId(aDone: Int, bDone: Int) = Supersets.next(listOf(entry("a", 0, "g", done = aDone), entry("b", 1, "g", done = bDone)))?.entry?.id
        assertEquals("a", nextId(0, 0))
        assertEquals("b", nextId(1, 0))
        assertEquals("a", nextId(1, 1))
        assertEquals("b", nextId(2, 1))
        assertEquals("a", nextId(2, 2))
        assertEquals("b", nextId(3, 2))
        assertNull(nextId(3, 3))
    }

    @Test fun `an exercise that has run out of sets is skipped`() {
        val run = listOf(entry("a", 0, "g", total = 2, done = 2), entry("b", 1, "g", total = 4, done = 2))
        assertEquals("b", Supersets.next(run)!!.entry.id)
    }

    @Test fun `rest starts only when a round is complete`() {
        // A1 done, B not yet: no rest, go straight to B
        assertFalse(Supersets.roundComplete(listOf(entry("a", 0, "g", done = 1), entry("b", 1, "g", done = 0)), "a"))
        // B1 done as well: rest
        assertTrue(Supersets.roundComplete(listOf(entry("a", 0, "g", done = 1), entry("b", 1, "g", done = 1)), "b"))
        // second round
        assertFalse(Supersets.roundComplete(listOf(entry("a", 0, "g", done = 2), entry("b", 1, "g", done = 1)), "a"))
        assertTrue(Supersets.roundComplete(listOf(entry("a", 0, "g", done = 2), entry("b", 1, "g", done = 2)), "b"))
    }

    @Test fun `the last set of a shorter exercise still ends the round`() {
        // A has 3 sets, B only 2: after A3 there is nothing left to wait for on B
        val run = listOf(entry("a", 0, "g", total = 3, done = 3), entry("b", 1, "g", total = 2, done = 2))
        assertTrue(Supersets.roundComplete(run, "a"))
    }
}
