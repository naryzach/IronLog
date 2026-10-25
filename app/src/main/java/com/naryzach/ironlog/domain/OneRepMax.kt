package com.naryzach.ironlog.domain

import kotlin.math.exp
import kotlin.math.pow

enum class OneRmFormula(val label: String, val formulaText: String) {
    EPLEY("Epley", "w × (1 + r / 30)"),
    BRZYCKI("Brzycki", "w × 36 / (37 − r)"),
    LOMBARDI("Lombardi", "w × r^0.10"),
    MAYHEW("Mayhew", "100 × w / (52.2 + 41.9 × e^(−0.055r))"),
    OCONNER("O'Conner", "w × (1 + r / 40)"),
    WATHAN("Wathan", "100 × w / (48.8 + 53.8 × e^(−0.075r))"),
}

object OneRepMax {
    /** Highest rep count we trust for an estimate - beyond this the formulas drift badly. */
    const val MAX_RELIABLE_REPS = 15

    /** Active formula synced from AppSettings so callers without explicit formula still use the user's choice. */
    @Volatile
    var defaultFormula: OneRmFormula = OneRmFormula.EPLEY

    /** Epley formula. A single is its own 1RM. */
    fun epley(weight: Double, reps: Int): Double =
        if (reps <= 1) weight else weight * (1.0 + reps / 30.0)

    fun brzycki(weight: Double, reps: Int): Double =
        if (reps <= 1) weight else weight * 36.0 / (37.0 - reps.coerceAtMost(36))

    fun lombardi(weight: Double, reps: Int): Double =
        if (reps <= 1) weight else weight * reps.toDouble().pow(0.10)

    fun mayhew(weight: Double, reps: Int): Double =
        if (reps <= 1) weight else 100.0 * weight / (52.2 + 41.9 * exp(-0.055 * reps))

    fun oconner(weight: Double, reps: Int): Double =
        if (reps <= 1) weight else weight * (1.0 + reps / 40.0)

    fun wathan(weight: Double, reps: Int): Double =
        if (reps <= 1) weight else 100.0 * weight / (48.8 + 53.8 * exp(-0.075 * reps))

    fun calculate(weight: Double, reps: Int, formula: OneRmFormula = defaultFormula): Double = when (formula) {
        OneRmFormula.EPLEY -> epley(weight, reps)
        OneRmFormula.BRZYCKI -> brzycki(weight, reps)
        OneRmFormula.LOMBARDI -> lombardi(weight, reps)
        OneRmFormula.MAYHEW -> mayhew(weight, reps)
        OneRmFormula.OCONNER -> oconner(weight, reps)
        OneRmFormula.WATHAN -> wathan(weight, reps)
    }

    /** Estimated one-rep max, or null if the set is not usable (no weight, no reps, or too many reps). */
    fun estimate(weight: Double, reps: Int, formula: OneRmFormula = defaultFormula): Double? =
        if (weight > 0.0 && reps in 1..MAX_RELIABLE_REPS) calculate(weight, reps, formula) else null

    /** Weight you could lift for [reps] given a known 1RM. */
    fun weightForReps(oneRepMax: Double, reps: Int, formula: OneRmFormula = defaultFormula): Double {
        if (reps <= 1) return oneRepMax
        return when (formula) {
            OneRmFormula.EPLEY -> oneRepMax / (1.0 + reps / 30.0)
            OneRmFormula.BRZYCKI -> oneRepMax * (37.0 - reps.coerceAtMost(36)) / 36.0
            OneRmFormula.LOMBARDI -> oneRepMax / reps.toDouble().pow(0.10)
            OneRmFormula.MAYHEW -> oneRepMax * (52.2 + 41.9 * exp(-0.055 * reps)) / 100.0
            OneRmFormula.OCONNER -> oneRepMax / (1.0 + reps / 40.0)
            OneRmFormula.WATHAN -> oneRepMax * (48.8 + 53.8 * exp(-0.075 * reps)) / 100.0
        }
    }
}

