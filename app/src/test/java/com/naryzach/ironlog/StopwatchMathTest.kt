package com.naryzach.ironlog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StopwatchMathTest {
    @Test fun `counts whole seconds and rounds down`() {
        assertEquals(0, StopwatchMath.elapsedSeconds(startedAt = 1_000, now = 1_000))
        assertEquals(0, StopwatchMath.elapsedSeconds(startedAt = 1_000, now = 1_999))
        assertEquals(1, StopwatchMath.elapsedSeconds(startedAt = 1_000, now = 2_000))
        assertEquals(75, StopwatchMath.elapsedSeconds(startedAt = 0, now = 75_400))
    }

    @Test fun `never goes negative or past what the seconds box holds`() {
        assertEquals(0, StopwatchMath.elapsedSeconds(startedAt = 5_000, now = 1_000))
        assertEquals(StopwatchMath.MAX_SECONDS, StopwatchMath.elapsedSeconds(startedAt = 0, now = 3 * 3_600_000L))
    }

    @Test fun `a target of zero means none`() {
        assertNull(StopwatchMath.targetAfterMs(0))
        assertNull(StopwatchMath.targetAfterMs(-5))
        assertEquals(60_000L, StopwatchMath.targetAfterMs(60))
    }

    @Test fun `the start on the wall clock is how long ago it was, taken from now`() {
        // started 23 s ago on the phone's own clock
        assertEquals(1_000_000L - 23_000L, StopwatchMath.wallStart(startedAt = 5_000, elapsedNow = 28_000, wallNow = 1_000_000L))
        // started this very moment
        assertEquals(1_000_000L, StopwatchMath.wallStart(startedAt = 5_000, elapsedNow = 5_000, wallNow = 1_000_000L))
        // a clock reading from before the start never puts it in the future
        assertEquals(1_000_000L, StopwatchMath.wallStart(startedAt = 5_000, elapsedNow = 4_000, wallNow = 1_000_000L))
    }

    @Test fun `the display ticks just after each whole second`() {
        // 300 ms into a second: 700 ms to go, plus the small buffer
        assertEquals(705L, StopwatchMath.msToNextTick(startedAt = 0, now = 1_300))
        // exactly on a second: a full second to the next one
        assertEquals(1_005L, StopwatchMath.msToNextTick(startedAt = 0, now = 4_000))
    }
}
