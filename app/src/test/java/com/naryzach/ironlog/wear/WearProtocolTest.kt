package com.naryzach.ironlog.wear

import com.naryzach.ironlog.wear.protocol.AdjustRepsRequest
import com.naryzach.ironlog.wear.protocol.AdjustWeightRequest
import com.naryzach.ironlog.wear.protocol.WearJson
import com.naryzach.ironlog.wear.protocol.WearWorkoutState
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class WearProtocolTest {
    @Test fun `a snapshot survives the trip to the watch`() {
        val state = WearWorkoutState(
            hasActiveWorkout = true,
            workoutId = "w1",
            exerciseName = "Back Squat",
            equipmentLabel = "Barbell",
            setType = "warmup",
            setLabel = "Warm-up 1 of 2",
            supersetLabel = "Superset 1 of 2",
            notes = "5/3/1 PR set",
            completedSets = 3,
            workoutTotalSets = 12,
            weightKg = 102.5,
            weightDisplay = "225",
            reps = 5,
            previousSummary = "220 lb × 5",
            isResting = true,
            restTotalSec = 120,
            restEndsAtWall = 1_700_000_000_000L,
            timestamp = 1_700_000_000_123L, // its default is "now", which would make the comparison depend on the clock
        )
        assertEquals(state, WearJson.decodeFromString<WearWorkoutState>(WearJson.encodeToString(state)))
    }

    @Test fun `a field this version does not know is skipped, not fatal`() {
        // what a newer phone build could send to a watch that has not been updated yet, and the other way round
        val fromNewerPhone = """{"hasActiveWorkout":true,"exerciseName":"Row","weightDisplay":"60","supersetLabel":"A2","heartZones":[1,2,3]}"""
        val decoded = WearJson.decodeFromString<WearWorkoutState>(fromNewerPhone)
        assertEquals("Row", decoded.exerciseName)
        assertEquals("60", decoded.weightDisplay)

        assertEquals(3, WearJson.decodeFromString<AdjustRepsRequest>("""{"delta":3,"fast":true}""").delta)
        assertEquals(5.0, WearJson.decodeFromString<AdjustWeightRequest>("""{"deltaUnits":5.0,"note":"x"}""").deltaUnits, 0.0)
    }

    @Test fun `the step sizes and a running timer survive the trip too`() {
        val state = WearWorkoutState(
            hasActiveWorkout = true, trackType = "duration", durationSec = 60,
            weightSteps = listOf(5.0, 2.5, 1.0), secondSteps = listOf(10, 1),
            timerRunning = true, timerStartedAtWall = 1_700_000_000_000L, timerTargetSec = 60,
            timestamp = 1_700_000_000_123L,
        )
        assertEquals(state, WearJson.decodeFromString<WearWorkoutState>(WearJson.encodeToString(state)))
    }

    @Test fun `a snapshot from a phone that predates timers and step sizes still reads`() {
        // an old phone sends none of the new fields: no timer running, and no list of steps (the watch falls back to weightStep)
        val decoded = WearJson.decodeFromString<WearWorkoutState>(
            """{"hasActiveWorkout":true,"weightStep":2.5,"trackType":"duration","durationSec":45}""",
        )
        assertFalse(decoded.timerRunning)
        assertEquals(0L, decoded.timerStartedAtWall)
        assertEquals(emptyList<Double>(), decoded.weightSteps)
        assertEquals(emptyList<Int>(), decoded.secondSteps)
        assertEquals(2.5, decoded.weightStep, 0.0)
    }

    @Test fun `fields that are missing take their defaults`() {
        val decoded = WearJson.decodeFromString<WearWorkoutState>("""{"hasActiveWorkout":true}""")
        assertFalse(decoded.isResting)
        assertEquals("weight_reps", decoded.trackType)
        assertEquals("", decoded.setLabel)
        assertEquals("", decoded.notes)
        assertNull(decoded.supersetLabel)
        assertNull(decoded.previousSummary)
    }
}
