package com.naryzach.ironlog.wear

import com.naryzach.ironlog.wear.protocol.WearWorkoutState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WearPublishGateTest {
    private val resting = WearWorkoutState(
        hasActiveWorkout = true,
        workoutId = "w1",
        exerciseName = "Bench Press",
        weightDisplay = "135",
        reps = 8,
        isResting = true,
        restTotalSec = 90,
        restEndsAtWall = 1_000_000L,
        restRemainingSec = 90,
        timestamp = 1L,
    )

    @Test fun `the first snapshot is always sent`() {
        assertTrue(WearPublishGate().hasChanged(resting))
    }

    @Test fun `the rest ticking down and a new timestamp are not a change`() {
        val gate = WearPublishGate()
        gate.sent(resting)
        assertFalse(gate.hasChanged(resting.copy(restRemainingSec = 41, timestamp = 99_999L)))
    }

    @Test fun `anything the watch shows is a change`() {
        val gate = WearPublishGate()
        gate.sent(resting)
        assertTrue("weight", gate.hasChanged(resting.copy(weightDisplay = "140")))
        assertTrue("reps", gate.hasChanged(resting.copy(reps = 9)))
        assertTrue("setType", gate.hasChanged(resting.copy(setType = "drop", setLabel = "Drop set")))
        assertTrue("notes", gate.hasChanged(resting.copy(notes = "AMRAP")))
        assertTrue("rest adjusted", gate.hasChanged(resting.copy(restEndsAtWall = 1_015_000L, restTotalSec = 105)))
        assertTrue("rest finished", gate.hasChanged(resting.copy(isResting = false, restEndsAtWall = 0L, restTotalSec = 0)))
        assertTrue("workout finished", gate.hasChanged(WearWorkoutState(hasActiveWorkout = false)))
    }

    @Test fun `a stopwatch starting or stopping is a change, its start time jittering by milliseconds is not`() {
        val gate = WearPublishGate()
        val timing = resting.copy(isResting = false, trackType = "duration", timerRunning = true, timerStartedAtWall = 5_000_123L, timerTargetSec = 60)
        gate.sent(timing)
        assertFalse("same timer, rebuilt a few ms later", gate.hasChanged(timing.copy(timerStartedAtWall = 5_000_131L)))
        assertTrue("stopped", gate.hasChanged(timing.copy(timerRunning = false, timerStartedAtWall = 0L, timerTargetSec = 0)))
        assertTrue("started a second later", gate.hasChanged(timing.copy(timerStartedAtWall = 6_500_000L)))
        assertTrue("step sizes edited on the phone", gate.hasChanged(timing.copy(secondSteps = listOf(10, 1))))
    }

    @Test fun `a snapshot that was not sent is still new next time`() {
        // a failed send never calls sent(), so the same snapshot is offered again when the collector resumes
        val gate = WearPublishGate()
        assertTrue(gate.hasChanged(resting))
        assertTrue(gate.hasChanged(resting))
    }

    @Test fun `going back to an earlier state is a change`() {
        val gate = WearPublishGate()
        gate.sent(resting)
        gate.sent(resting.copy(isResting = false, restEndsAtWall = 0L))
        assertTrue(gate.hasChanged(resting))
    }
}
