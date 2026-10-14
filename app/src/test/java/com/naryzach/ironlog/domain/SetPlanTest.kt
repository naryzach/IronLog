package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.TrackType
import com.naryzach.ironlog.data.db.SetEntity
import com.naryzach.ironlog.data.repo.RoutineDraftItem
import com.naryzach.ironlog.data.repo.toDetailed
import com.naryzach.ironlog.data.repo.toSimple
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SetPlanTest {
    private val plan = listOf(
        PlannedSet(SetType.WARMUP, 20.0, 10),
        PlannedSet(SetType.WARMUP, 60.5, 5),
        PlannedSet(SetType.NORMAL, 100.0, 5),
        PlannedSet(SetType.NORMAL, null, 8),
        PlannedSet(SetType.DROP, 80.0, null),
        PlannedSet(SetType.FAILURE),
    )

    @Test fun `a plan survives being saved and read back`() {
        val text = SetPlan.encode(plan)
        assertEquals("W:20:10;W:60.5:5;N:100:5;N::8;D:80:;F::", text)
        assertEquals(plan, SetPlan.decode(text))
    }

    @Test fun `blank or unreadable text is no plan`() {
        assertNull(SetPlan.decode(null))
        assertNull(SetPlan.decode(""))
        assertNull(SetPlan.decode("  ;  "))
    }

    @Test fun `odd input is read as far as it makes sense`() {
        val sets = SetPlan.decode("x:abc:-3;W:0:0")!!
        assertEquals(PlannedSet(SetType.NORMAL, null, null), sets[0]) // unknown type is a working set, junk numbers are "not set"
        assertEquals(PlannedSet(SetType.WARMUP, null, null), sets[1]) // zero means not set too
    }

    @Test fun `working sets leave out the warm-ups and the rep range comes from them`() {
        assertEquals(4, SetPlan.workingSets(plan))
        assertEquals(5..8, SetPlan.repsRange(plan))
        assertNull(SetPlan.repsRange(listOf(PlannedSet(SetType.WARMUP, 20.0, 10), PlannedSet())))
    }

    // ---- what a new workout starts with ----------------------------------------------------

    private fun done(i: Int, type: SetType) = SetEntity("s$i", "e", i, 50.0, 8, type = type, completed = true)

    @Test fun `an exercise added on its own takes last time's shape, types included`() {
        val last = listOf(done(0, SetType.WARMUP), done(1, SetType.WARMUP), done(2, SetType.NORMAL), done(3, SetType.NORMAL), done(4, SetType.FAILURE))
        assertEquals(
            listOf(SetType.WARMUP, SetType.WARMUP, SetType.NORMAL, SetType.NORMAL, SetType.FAILURE),
            SetStructure.fromPrevious(last).map { it.type },
        )
        assertEquals(listOf(SetType.NORMAL), SetStructure.fromPrevious(emptyList()).map { it.type })
    }

    @Test fun `a simple routine copies last time's warm-ups and the kind of each working set`() {
        val last = listOf(done(0, SetType.WARMUP), done(1, SetType.NORMAL), done(2, SetType.NORMAL), done(3, SetType.DROP))
        val seeds = SetStructure.forRoutine(plan = null, targetSets = 4, previous = last)
        assertEquals(listOf(SetType.WARMUP, SetType.NORMAL, SetType.NORMAL, SetType.DROP, SetType.NORMAL), seeds.map { it.type })
        assertTrue(seeds.all { it.weightKg == 0.0 && it.reps == 0 }) // numbers stay empty: last time's show as suggestions
    }

    @Test fun `a simple routine with no history is just its working sets`() {
        assertEquals(List(3) { SetType.NORMAL }, SetStructure.forRoutine(null, 3, emptyList()).map { it.type })
    }

    @Test fun `a detailed routine gives exactly its plan`() {
        val seeds = SetStructure.forRoutine(plan, targetSets = 99, previous = listOf(done(0, SetType.DROP)))
        assertEquals(6, seeds.size)
        assertEquals(SetSeed(SetType.WARMUP, 20.0, 10), seeds[0])
        assertEquals(SetSeed(SetType.NORMAL, 0.0, 8), seeds[3]) // no weight planned -> empty, so last time's shows
        assertEquals(SetType.FAILURE, seeds[5].type)
    }

    // ---- switching an exercise between simple and detailed -----------------------------------

    @Test fun `switching to detailed makes one working set per simple set`() {
        val d = RoutineDraftItem("ex", targetSets = 3, repsMin = 8, repsMax = 10).toDetailed()
        assertEquals(List(3) { PlannedSet(SetType.NORMAL, null, 10) }, d.plan)
    }

    @Test fun `switching back to simple keeps the working sets and remembers the detail`() {
        val detailed = RoutineDraftItem("ex", plan = plan)
        val simple = detailed.toSimple()
        assertNull(simple.plan)
        assertEquals(4, simple.targetSets)
        assertEquals(5, simple.repsMin)
        assertEquals(8, simple.repsMax)
        // going back and forth does not lose the warm-ups and weights
        assertEquals(plan, simple.toDetailed().plan)
    }

    @Test fun `already simple or already detailed stays as it is`() {
        val simple = RoutineDraftItem("ex")
        assertEquals(simple, simple.toSimple())
        val detailed = RoutineDraftItem("ex", plan = plan)
        assertEquals(detailed, detailed.toDetailed())
    }

    // ---- tapping last time's numbers ------------------------------------------------------------

    @Test fun `tapping last time copies its weight and reps over what was there`() {
        val mine = SetEntity("m", "e", 0, 40.0, 3, type = SetType.DROP)
        val taken = SetFill.take(mine, SetEntity("p", "e", 0, 60.0, 8), TrackType.WEIGHT_REPS)
        assertEquals(60.0, taken.weightKg, 0.0)
        assertEquals(8, taken.reps)
        assertEquals(SetType.DROP, taken.type) // the kind of set is not touched
        val timed = SetFill.take(mine, SetEntity("p", "e", 0, 0.0, 0, durationSec = 45), TrackType.DURATION)
        assertEquals(45, timed.durationSec)
        assertEquals(40.0, timed.weightKg, 0.0)
    }
}
