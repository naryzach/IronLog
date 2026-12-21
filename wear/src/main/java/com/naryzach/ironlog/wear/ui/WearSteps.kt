package com.naryzach.ironlog.wear.ui

import com.naryzach.ironlog.wear.protocol.WearWorkoutState
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/*
 * The small pure parts of the watch's steppers and stopwatch, apart from the screens so they can be tested.
 */

/** The weight sizes the stepper cycles through, from the phone's setting; an older phone sends only [WearWorkoutState.weightStep]. */
fun weightStepsOf(state: WearWorkoutState): List<Double> =
    state.weightSteps.filter { it > 0.0 }.ifEmpty { listOf(state.weightStep.takeIf { it > 0.0 } ?: 5.0) }

/** The same for seconds of a timed set; an older phone gave a fixed 5. */
fun secondStepsOf(state: WearWorkoutState): List<Int> = state.secondSteps.filter { it > 0 }.ifEmpty { listOf(5) }

/** The step after [index] in a list of [size], wrapping; 0 when there is nothing to cycle. */
fun nextStepIndex(index: Int, size: Int): Int = if (size <= 0) 0 else (index + 1) % size

/** A step as it reads on a label: "5", "2.5", "1.25". */
fun stepText(step: Double): String {
    val rounded = (step * 100).roundToLong() / 100.0
    return if (abs(rounded - rounded.roundToLong()) < 1e-9) rounded.roundToLong().toString()
    else rounded.toString().trimEnd('0').trimEnd('.')
}

/** A weight after a +/- tap, to two decimals and never below zero, as the stepper shows it ("BW" for no added weight). */
fun steppedWeightText(currentDisplay: String, delta: Double, bodyweight: Boolean): String {
    val now = currentDisplay.toDoubleOrNull() ?: 0.0
    val next = (((now + delta).coerceAtLeast(0.0)) * 100).roundToLong() / 100.0
    return if (bodyweight && next == 0.0) "BW" else stepText(next)
}

/** Whole seconds on a stopwatch that began at [startedAtWall] on the wall clock; 0 before it began. */
fun timerSeconds(startedAtWall: Long, nowWall: Long): Int =
    ((nowWall - startedAtWall).coerceAtLeast(0L) / 1000L).coerceAtMost(9999L).toInt()

/** Seconds as a clock: "0:07", "1:23". */
fun clockText(totalSec: Int): String {
    val t = totalSec.coerceAtLeast(0)
    return String.format(Locale.US, "%d:%02d", t / 60, t % 60)
}
