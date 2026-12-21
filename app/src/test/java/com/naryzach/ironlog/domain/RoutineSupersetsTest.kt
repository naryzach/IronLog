package com.naryzach.ironlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoutineSupersetsTest {
    private val none: String? = null

    @Test fun neighborsWithTheSameIdAreOneSuperset() {
        val ids = listOf(none, "a", "a", none, "b", "b", "b")
        assertEquals(listOf(1..2, 4..6), RoutineSupersets.runs(ids))
    }

    @Test fun aLoneIdOrSeparatedMembersAreNotSupersets() {
        assertEquals(emptyList<IntRange>(), RoutineSupersets.runs(listOf("a", none, none)))
        // the same id on two exercises with another one between them is not a superset
        assertEquals(emptyList<IntRange>(), RoutineSupersets.runs(listOf("a", none, "a")))
    }

    @Test fun partOfGivesPositionAndSize() {
        val ids = listOf(none, "a", "a", "a")
        assertNull(RoutineSupersets.partOf(ids, 0))
        assertEquals(1 to 3, RoutineSupersets.partOf(ids, 1))
        assertEquals(3 to 3, RoutineSupersets.partOf(ids, 3))
    }

    @Test fun normalizeClearsIdsThatAreNotRealSupersets() {
        assertEquals(listOf("a", "a", null, null, null), RoutineSupersets.normalize(listOf("a", "a", "b", null, "a")))
    }

    @Test fun joinWithNextMakesANewSupersetWhenNeitherHasOne() {
        val out = RoutineSupersets.joinWithNext(listOf(none, none, none), 0) { "new" }
        assertEquals(listOf("new", "new", null), out)
    }

    @Test fun joinWithNextExtendsTheUpperSuperset() {
        val out = RoutineSupersets.joinWithNext(listOf("a", "a", none), 1) { "new" }
        assertEquals(listOf("a", "a", "a"), out)
    }

    @Test fun joinWithNextPullsTheLowerExerciseIntoItsSuperset() {
        val out = RoutineSupersets.joinWithNext(listOf(none, "b", "b"), 0) { "new" }
        assertEquals(listOf("b", "b", "b"), out)
    }

    @Test fun joiningTwoSupersetsMergesThem() {
        val out = RoutineSupersets.joinWithNext(listOf("a", "a", "b", "b"), 1) { "new" }
        assertEquals(listOf("a", "a", "a", "a"), out)
    }

    @Test fun joinOnTheLastExerciseOrOutOfRangeChangesNothing() {
        val ids = listOf("a", none)
        assertEquals(ids, RoutineSupersets.joinWithNext(ids, 1))
        assertEquals(ids, RoutineSupersets.joinWithNext(ids, 5))
    }

    @Test fun leaveClearsOnlyThatExercise() {
        assertEquals(listOf("a", null, "a"), RoutineSupersets.leave(listOf("a", "a", "a"), 1))
        // what is left of a pair is no longer a superset once the list is normalized
        assertEquals(listOf(null, null), RoutineSupersets.normalize(RoutineSupersets.leave(listOf("a", "a"), 0)))
    }
}
