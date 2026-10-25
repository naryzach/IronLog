package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.Muscle
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.db.SetEntity
import com.naryzach.ironlog.data.db.WorkoutExerciseEntity
import com.naryzach.ironlog.data.db.WorkoutFull
import kotlin.math.abs

/** One exercise as shown in a finished workout's summary. */
data class ExerciseSummary(
    val entry: WorkoutExerciseEntity,
    val exercise: ExerciseEntity?,
    /** The sets that were actually done, in order. */
    val sets: List<SetEntity>,
    /** The set to headline: best estimated 1RM, else heaviest, else most reps / longest. Warm-ups never count. */
    val best: SetEntity?,
    /** Set when this session beat the exercise's previous best. */
    val record: PrEvent?,
    /** The set that earned [record], so the list can flag it. */
    val recordSetId: String?,
)

/** Everything the read-only view of a finished workout shows. */
data class WorkoutSummary(
    val durationMs: Long,
    val volumeKg: Double,
    /** Completed sets including warm-ups (the same count the editable screen shows). */
    val sets: Int,
    val warmupSets: Int,
    val reps: Int,
    val records: Int,
    val exercises: List<ExerciseSummary>,
    /** Hard sets per muscle in this workout: primary 1, secondary 0.5 (warm-ups excluded). */
    val muscleLoad: Map<Muscle, Double>,
) {
    companion object {
        /**
         * @param records the personal records set in this workout, by exercise id
         *   (see [Analytics.personalRecordEvents], filtered to this workout).
         */
        fun of(
            workout: WorkoutFull,
            exercises: Map<String, ExerciseEntity>,
            records: Map<String, PrEvent>,
            formula: OneRmFormula = OneRepMax.defaultFormula,
        ): WorkoutSummary {
            val w = workout.workout
            val perExercise = workout.orderedEntries.map { entry ->
                val done = entry.orderedSets.filter { it.completed }
                val working = done.filter { it.type != SetType.WARMUP }
                val record = records[entry.entry.exerciseId]
                ExerciseSummary(
                    entry = entry.entry,
                    exercise = exercises[entry.entry.exerciseId],
                    sets = done,
                    best = working.maxWithOrNull(
                        compareBy<SetEntity>({ OneRepMax.estimate(it.weightKg, it.reps, formula) ?: 0.0 }, { it.weightKg }, { it.reps }, { it.durationSec }),
                    ),
                    record = record,
                    recordSetId = record?.let { r ->
                        working.firstOrNull { abs(it.weightKg - r.weightKg) < 1e-6 && it.reps == r.reps }?.id
                    },
                )
            }

            val load = HashMap<Muscle, Double>()
            for (e in perExercise) {
                val ex = e.exercise ?: continue
                val hard = e.sets.count { it.type != SetType.WARMUP }
                if (hard == 0) continue
                ex.primaryMuscles.forEach { load.merge(it, hard * 1.0, Double::plus) }
                ex.secondaryMuscles.forEach { load.merge(it, hard * 0.5, Double::plus) }
            }

            val done = perExercise.flatMap { it.sets }
            val working = done.filter { it.type != SetType.WARMUP }
            return WorkoutSummary(
                durationMs = ((w.finishedAt ?: w.startedAt) - w.startedAt).coerceAtLeast(0),
                volumeKg = working.sumOf { it.weightKg * it.reps },
                sets = done.size,
                warmupSets = done.size - working.size,
                reps = working.sumOf { it.reps },
                records = perExercise.count { it.record != null },
                exercises = perExercise,
                muscleLoad = load,
            )
        }
    }
}
