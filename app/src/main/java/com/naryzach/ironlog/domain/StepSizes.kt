package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.WeightUnit
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * The sizes the +/- buttons go by in focus mode and on the watch. The first is what they use to begin with; tapping the
 * small step label next to the unit moves on to the next one, and back around. Weights are in the current unit.
 */
object StepSizes {
    /** Most steps to cycle through; more than this is more to tap through than to type. */
    const val MAX_STEPS = 3

    const val MAX_WEIGHT_STEP = 100.0
    const val MAX_SECONDS_STEP = 600

    fun defaultWeight(unit: WeightUnit): List<Double> = if (unit == WeightUnit.LB) listOf(5.0, 2.5, 1.0) else listOf(2.5, 1.25, 0.5)

    val defaultSeconds: List<Int> = listOf(5, 1)

    /** What was typed, made usable: positive, to two decimals, no repeats, at most [MAX_STEPS]; the defaults if nothing is left. */
    fun cleanWeight(values: List<Double?>, unit: WeightUnit): List<Double> =
        values.asSequence().filterNotNull()
            .map { (it * 100).roundToLong() / 100.0 }
            .filter { it > 0.0 && it <= MAX_WEIGHT_STEP }
            .distinct().take(MAX_STEPS).toList()
            .ifEmpty { defaultWeight(unit) }

    fun cleanSeconds(values: List<Int?>): List<Int> =
        values.asSequence().filterNotNull()
            .filter { it in 1..MAX_SECONDS_STEP }
            .distinct().take(MAX_STEPS).toList()
            .ifEmpty { defaultSeconds }

    fun encodeWeight(steps: List<Double>): String = steps.joinToString(";")

    /** Empty when [text] holds nothing usable (the caller then falls back to the defaults). */
    fun decodeWeight(text: String): List<Double> =
        text.split(';').mapNotNull { it.trim().toDoubleOrNull() }
            .filter { it > 0.0 && it <= MAX_WEIGHT_STEP }.distinct().take(MAX_STEPS)

    fun encodeSeconds(steps: List<Int>): String = steps.joinToString(";")

    fun decodeSeconds(text: String): List<Int> =
        text.split(';').mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..MAX_SECONDS_STEP }.distinct().take(MAX_STEPS)

    /** A step as it reads on a label: "5", "2.5", "1.25". */
    fun label(step: Double): String {
        val rounded = (step * 100).roundToLong() / 100.0
        return if (abs(rounded - rounded.roundToLong()) < 1e-9) rounded.roundToLong().toString()
        else rounded.toString().trimEnd('0').trimEnd('.')
    }

    /** Index of the step after [index] in a list of [size] (wraps); 0 when there is nothing to cycle. */
    fun next(index: Int, size: Int): Int = if (size <= 0) 0 else (index + 1) % size
}
