package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.db.SetEntity
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.data.settings.defaultDumbbellStep
import java.util.Locale
import kotlin.math.roundToInt

/** Which weight reference a percentage-based set scales from. */
enum class PercentBase(val code: String, val label: String) {
    ONE_RM("", "1RM"),
    TRAINING_MAX("TM", "TM"),
    WORKING_WEIGHT("TW", "Train Wt");

    companion object {
        fun fromCode(raw: String): PercentBase = when (raw.trim().uppercase()) {
            "TM", "TRAINING_MAX" -> TRAINING_MAX
            "TW", "WORKING", "WORKING_WEIGHT", "TRAINING", "TRAINING_WEIGHT" -> WORKING_WEIGHT
            else -> ONE_RM
        }
    }
}

/**
 * One set of a detailed routine exercise. A missing weight or reps means "use what you did last time",
 * unless [oneRmPercent] is specified (resolved against [referenceOneRmKg] or the user's [percentBase] weight).
 */
data class PlannedSet(
    val type: SetType = SetType.NORMAL,
    val weightKg: Double? = null,
    val reps: Int? = null,
    val oneRmPercent: Double? = null,
    val referenceOneRmKg: Double? = null,
    val percentBase: PercentBase = PercentBase.ONE_RM,
    val isTrainingWeight: Boolean = false,
)

/** A set a new workout starts with. */
data class SetSeed(
    val type: SetType = SetType.NORMAL,
    val weightKg: Double = 0.0,
    val reps: Int = 0,
    val isTrainingWeight: Boolean = false,
    val trainingWeightPercent: Double? = null,
    val trainingMaxPercent: Double? = null,
)

/**
 * Detailed routines spell out every set. They are stored in one text column as `type:weightOrPercent:reps` separated by
 * semicolons - `W:60:8;N:100:5;N::;D:80:10`, `W:50%:5;N:80%@120:3`, or `W:50%TW:5;N:TW:5;N:85%TW:8` - where the type is
 * N(ormal), W(arm-up), D(rop) or F(ailure) and an empty weight or reps means "not set".
 */
object SetPlan {
    private fun code(t: SetType) = when (t) { SetType.NORMAL -> "N"; SetType.WARMUP -> "W"; SetType.DROP -> "D"; SetType.FAILURE -> "F" }
    private fun type(c: String) = when (c.trim().uppercase()) { "W" -> SetType.WARMUP; "D" -> SetType.DROP; "F" -> SetType.FAILURE; else -> SetType.NORMAL }

    private fun formatNumber(value: Double): String =
        if (value == Math.rint(value)) value.toLong().toString()
        else "%.4f".format(Locale.US, value).trimEnd('0').trimEnd('.')

    fun encode(sets: List<PlannedSet>): String = sets.joinToString(";") { s ->
        val w = when {
            s.isTrainingWeight -> s.weightKg?.takeIf { it > 0.0 }?.let { "TW@${formatNumber(it)}" } ?: "TW"
            s.oneRmPercent != null && s.oneRmPercent > 0.0 -> {
                val pct = "${formatNumber(s.oneRmPercent)}%${s.percentBase.code}"
                val ref = s.referenceOneRmKg?.takeIf { it > 0.0 }?.let { "@${formatNumber(it)}" }.orEmpty()
                "$pct$ref"
            }
            s.weightKg != null -> formatNumber(s.weightKg)
            else -> ""
        }
        "${code(s.type)}:$w:${s.reps ?: ""}"
    }

    /** The sets in [text], or null when there is no plan (null, blank or unreadable). */
    fun decode(text: String?): List<PlannedSet>? {
        if (text.isNullOrBlank()) return null
        val sets = text.split(';').filter { it.isNotBlank() }.map { part ->
            val bits = part.split(':')
            val weightBit = bits.getOrNull(1)?.trim().orEmpty()
            var weightKg: Double? = null
            var oneRmPercent: Double? = null
            var referenceOneRmKg: Double? = null
            var percentBase = PercentBase.ONE_RM
            var isTrainingWeight = false
            if (weightBit.isNotEmpty()) {
                val pctIdx = weightBit.indexOf('%')
                when {
                    pctIdx >= 0 -> {
                        oneRmPercent = weightBit.substring(0, pctIdx).toDoubleOrNull()?.takeIf { it > 0.0 }
                        if (oneRmPercent != null) {
                            val rest = weightBit.substring(pctIdx + 1)
                            val atIdx = rest.indexOf('@')
                            val basePart = if (atIdx >= 0) rest.substring(0, atIdx) else rest
                            percentBase = PercentBase.fromCode(basePart)
                            if (atIdx >= 0) {
                                referenceOneRmKg = rest.substring(atIdx + 1).toDoubleOrNull()?.takeIf { it > 0.0 }
                            }
                        }
                    }
                    weightBit.equals("TW", ignoreCase = true) || weightBit.startsWith("TW@", ignoreCase = true) -> {
                        isTrainingWeight = true
                        percentBase = PercentBase.WORKING_WEIGHT
                        val atIdx = weightBit.indexOf('@')
                        if (atIdx >= 0) {
                            weightKg = weightBit.substring(atIdx + 1).toDoubleOrNull()?.takeIf { it > 0.0 }
                        }
                    }
                    else -> weightKg = weightBit.toDoubleOrNull()?.takeIf { it > 0.0 }
                }
            }
            PlannedSet(
                type = type(bits.getOrElse(0) { "N" }),
                weightKg = weightKg,
                reps = bits.getOrNull(2)?.takeIf { it.isNotBlank() }?.toIntOrNull()?.takeIf { it > 0 },
                oneRmPercent = oneRmPercent,
                referenceOneRmKg = referenceOneRmKg,
                percentBase = percentBase,
                isTrainingWeight = isTrainingWeight,
            )
        }
        return sets.takeIf { it.isNotEmpty() }
    }

    /** Sets that are not warm-ups: what "3 sets" means everywhere else in the app. */
    fun workingSets(sets: List<PlannedSet>): Int = sets.count { it.type != SetType.WARMUP }

    /** The lowest and highest planned reps of the working sets, or null when none say. */
    fun repsRange(sets: List<PlannedSet>): IntRange? {
        val reps = sets.filter { it.type != SetType.WARMUP }.mapNotNull { it.reps }
        return if (reps.isEmpty()) null else reps.min()..reps.max()
    }
}

/** Default rep count used when deriving a working weight from 1RM with no planned working reps. */
private const val DEFAULT_WORKING_REPS = 5

/** What sets a new exercise starts with. Set types (warm-up, drop, failure) are carried over so you can see them at a glance. */
object SetStructure {
    /** An exercise added on its own takes the shape of last time - how many sets and what kind - or a single working set. */
    fun fromPrevious(previous: List<SetEntity>, max: Int = 12): List<SetSeed> =
        previous.take(max).map { SetSeed(it.type) }.ifEmpty { listOf(SetSeed()) }

    /** Estimates a 90% Training Max from [oneRmKg], rounded to the available increments for [equipment]. */
    fun deriveTrainingMaxKg(
        oneRmKg: Double,
        equipment: Equipment?,
        settings: AppSettings,
    ): Double = resolvePercentWeightKg(oneRmKg, 90.0, equipment, settings)

    /**
     * Estimates a working/training weight from [oneRmKg] for the planned working reps (or [DEFAULT_WORKING_REPS]
     * when none are specified), rounded to the available increments for [equipment].
     */
    fun deriveWorkingWeightKg(
        oneRmKg: Double,
        plan: List<PlannedSet>?,
        equipment: Equipment?,
        settings: AppSettings,
    ): Double {
        if (oneRmKg <= 0.0) return 0.0
        val targetReps = plan.orEmpty()
            .filter { it.type != SetType.WARMUP }
            .mapNotNull { it.reps }
            .firstOrNull { it > 0 }
            ?: DEFAULT_WORKING_REPS
        val estimated = OneRepMax.weightForReps(oneRmKg, targetReps, settings.oneRmFormula)
        return resolvePercentWeightKg(estimated, 100.0, equipment, settings)
    }

    /**
     * Converts a 1RM and percentage into a load rounded to the user's available increments for [equipment].
     * Bar-loaded equipment floors at its bar weight; non-barbell equipment floors at one increment step.
     */
    fun resolvePercentWeightKg(
        oneRmKg: Double,
        percent: Double,
        equipment: Equipment?,
        settings: AppSettings,
    ): Double {
        if (oneRmKg <= 0.0 || percent <= 0.0) return 0.0
        val unit = settings.unit
        val rawDisplay = unit.fromKg(oneRmKg * (percent / 100.0))
        val roundedDisplay = when {
            equipment == null || equipment.isBarLoaded -> {
                val barDisplay = settings.barWeightFor(equipment ?: Equipment.BARBELL)
                val step = settings.smallestBarIncrement().takeIf { it > 0.0 } ?: if (unit == WeightUnit.KG) 2.5 else 5.0
                ((rawDisplay / step).roundToInt() * step).coerceAtLeast(barDisplay)
            }
            equipment == Equipment.DUMBBELL -> {
                val step = settings.smallestDumbbellIncrement().takeIf { it > 0.0 } ?: unit.defaultDumbbellStep()
                ((rawDisplay / step).roundToInt() * step).coerceAtLeast(step)
            }
            else -> {
                val step = if (unit == WeightUnit.KG) 2.5 else 5.0
                ((rawDisplay / step).roundToInt() * step).coerceAtLeast(step)
            }
        }
        return unit.toKg(roundedDisplay)
    }

    /**
     * Sets for one routine exercise. A detailed routine gives its explicit plan (resolving any percentage sets using
     * [PlannedSet.referenceOneRmKg] or [autoOneRmKg] / [autoTrainingMaxKg] / [autoWorkingWeightKg] according to
     * [PlannedSet.percentBase], rounded to [equipment] + [settings] increments when available).
     * A simple routine gives last time's warm-ups followed by [targetSets] working sets.
     */
    fun forRoutine(
        plan: List<PlannedSet>?,
        targetSets: Int,
        previous: List<SetEntity>,
        autoOneRmKg: Double = 0.0,
        autoTrainingMaxKg: Double = 0.0,
        autoWorkingWeightKg: Double = 0.0,
        equipment: Equipment? = null,
        settings: AppSettings? = null,
    ): List<SetSeed> {
        if (plan != null) {
            val twAnchor = plan.firstOrNull { it.isTrainingWeight }
            val twSeedKg = twAnchor?.weightKg?.takeIf { it > 0.0 } ?: 0.0
            return plan.map { s ->
                when {
                    s.isTrainingWeight -> SetSeed(
                        type = s.type,
                        weightKg = twSeedKg,
                        reps = s.reps ?: 0,
                        isTrainingWeight = true,
                    )
                    s.oneRmPercent != null -> {
                        val isTwDynamic = s.percentBase == PercentBase.WORKING_WEIGHT &&
                            twAnchor != null &&
                            (s.referenceOneRmKg == null || s.referenceOneRmKg <= 0.0)
                        val baseWeightKg = when {
                            isTwDynamic -> twSeedKg
                            s.referenceOneRmKg != null && s.referenceOneRmKg > 0.0 -> s.referenceOneRmKg
                            s.percentBase == PercentBase.TRAINING_MAX -> autoTrainingMaxKg
                            s.percentBase == PercentBase.WORKING_WEIGHT -> autoWorkingWeightKg
                            else -> autoOneRmKg
                        }
                        val kg = when {
                            baseWeightKg <= 0.0 -> 0.0
                            settings != null -> resolvePercentWeightKg(baseWeightKg, s.oneRmPercent, equipment, settings)
                            else -> baseWeightKg * (s.oneRmPercent / 100.0)
                        }
                        SetSeed(
                            type = s.type,
                            weightKg = kg,
                            reps = s.reps ?: 0,
                            trainingWeightPercent = if (isTwDynamic) s.oneRmPercent else null,
                            trainingMaxPercent = if (s.percentBase == PercentBase.TRAINING_MAX) s.oneRmPercent else null,
                        )
                    }
                    else -> SetSeed(s.type, s.weightKg ?: 0.0, s.reps ?: 0)
                }
            }
        }
        val warmups = previous.count { it.type == SetType.WARMUP }.coerceAtMost(5)
        val working = previous.filter { it.type != SetType.WARMUP }.map { it.type }
        return List(warmups) { SetSeed(SetType.WARMUP) } + List(targetSets.coerceAtLeast(1)) { SetSeed(working.getOrNull(it) ?: SetType.NORMAL) }
    }

    /**
     * Computes updated copies of uncompleted `%TW` sets (including warm-ups) whenever the Training Weight anchor set's
     * [trainingWeightKg] changes during a workout.
     */
    fun syncFromTrainingWeight(
        sets: List<SetEntity>,
        trainingWeightKg: Double,
        equipment: Equipment?,
        settings: AppSettings,
    ): List<SetEntity> = sets.mapNotNull { d ->
        val pct = d.trainingWeightPercent
        if (d.isTrainingWeight || d.completed || pct == null || pct <= 0.0) return@mapNotNull null
        val nextKg = if (trainingWeightKg > 0.0) {
            resolvePercentWeightKg(trainingWeightKg, pct, equipment, settings)
        } else 0.0
        d.copy(weightKg = nextKg)
    }

    /**
     * Computes updated copies of uncompleted `%TM` sets (including warm-ups) whenever an exercise's [trainingMaxKg]
     * is adjusted during a workout.
     */
    fun syncFromTrainingMax(
        sets: List<SetEntity>,
        trainingMaxKg: Double,
        equipment: Equipment?,
        settings: AppSettings,
    ): List<SetEntity> = sets.mapNotNull { d ->
        val pct = d.trainingMaxPercent
        if (d.completed || pct == null || pct <= 0.0) return@mapNotNull null
        val nextKg = if (trainingMaxKg > 0.0) {
            resolvePercentWeightKg(trainingMaxKg, pct, equipment, settings)
        } else 0.0
        d.copy(weightKg = nextKg)
    }
}
