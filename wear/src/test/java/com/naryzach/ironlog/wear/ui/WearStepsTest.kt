package com.naryzach.ironlog.wear.ui

import com.naryzach.ironlog.wear.protocol.WearWorkoutState
import org.junit.Assert.assertEquals
import org.junit.Test

class WearStepsTest {
    @Test fun theSizesComeFromThePhoneAndFallBackForAnOlderOne() {
        assertEquals(listOf(5.0, 2.5, 1.0), weightStepsOf(WearWorkoutState(weightSteps = listOf(5.0, 2.5, 1.0))))
        // an older phone only knows the one step
        assertEquals(listOf(2.5), weightStepsOf(WearWorkoutState(weightStep = 2.5)))
        assertEquals(listOf(10, 1), secondStepsOf(WearWorkoutState(secondSteps = listOf(10, 1))))
        assertEquals(listOf(5), secondStepsOf(WearWorkoutState()))
        // nonsense never gives a step of zero
        assertEquals(listOf(5.0), weightStepsOf(WearWorkoutState(weightSteps = listOf(0.0, -1.0), weightStep = 0.0)))
    }

    @Test fun cyclingWrapsAround() {
        assertEquals(1, nextStepIndex(0, 3))
        assertEquals(0, nextStepIndex(2, 3))
        assertEquals(0, nextStepIndex(4, 0))
    }

    @Test fun stepsReadAsPlainNumbers() {
        assertEquals("5", stepText(5.0))
        assertEquals("2.5", stepText(2.5))
        assertEquals("1.25", stepText(1.25))
    }

    @Test fun aTappedWeightIsKeptToTwoDecimals() {
        assertEquals("102.5", steppedWeightText("100", 2.5, bodyweight = false))
        assertEquals("101.25", steppedWeightText("102.5", -1.25, bodyweight = false))
        assertEquals("0", steppedWeightText("2.5", -5.0, bodyweight = false)) // never below zero
        assertEquals("BW", steppedWeightText("5", -5.0, bodyweight = true)) // bodyweight with nothing added
        assertEquals("2.5", steppedWeightText("BW", 2.5, bodyweight = true))
    }

    @Test fun theStopwatchCountsWholeSecondsFromItsStart() {
        assertEquals(0, timerSeconds(startedAtWall = 10_000, nowWall = 10_999))
        assertEquals(23, timerSeconds(startedAtWall = 10_000, nowWall = 33_400))
        assertEquals(0, timerSeconds(startedAtWall = 10_000, nowWall = 9_000)) // a watch clock a little behind the phone's
        assertEquals("0:07", clockText(7))
        assertEquals("1:23", clockText(83))
        assertEquals("0:00", clockText(-4))
    }
}
