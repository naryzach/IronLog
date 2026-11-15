package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.Muscle
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.db.SetRecord
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class WeekBucket(val weekStart: LocalDate, val workouts: Int, val sets: Int, val volumeKg: Double)

data class PrEvent(
    val exerciseId: String,
    val date: LocalDate,
    val weightKg: Double,
    val reps: Int,
    val e1rmKg: Double?,
    val weightPr: Boolean,
    val e1rmPr: Boolean,
    /** The workout this record was set in. */
    val workoutId: String = "",
)

data class Overview(
    val totalWorkouts: Int,
    val totalSets: Int,
    val totalVolumeKg: Double,
    val workoutsLast7Days: Int,
    val workoutsLast30Days: Int,
    val currentStreakWeeks: Int,
    val longestStreakWeeks: Int,
    val weeks: List<WeekBucket>,
    val recentPrs: List<PrEvent>,
)

data class SessionPoint(
    val workoutId: String,
    val date: LocalDate,
    val topWeightKg: Double,
    val topWeightReps: Int = 0,
    val bestE1rmKg: Double?,
    val bestE1rmWeightKg: Double = 0.0,
    val bestE1rmReps: Int = 0,
    val volumeKg: Double,
    val totalReps: Int,
    val sets: Int,
    val totalSeconds: Int,
)

data class RepRecord(
    val reps: Int,
    val weightKg: Double,
    val date: LocalDate,
    val workoutId: String = "",
    val e1rmKg: Double? = null,
    val volumeKg: Double = weightKg * reps,
)

data class WeightRepRecord(
    val weightKg: Double,
    val reps: Int,
    val date: LocalDate,
    val workoutId: String = "",
)

data class ExerciseStats(
    val sessions: List<SessionPoint>,
    val heaviestKg: Double,
    val heaviestReps: Int = 0,
    val heaviestDate: LocalDate? = null,
    val heaviestWorkoutId: String? = null,
    val bestE1rmKg: Double?,
    val bestE1rmWeightKg: Double = 0.0,
    val bestE1rmReps: Int = 0,
    val bestE1rmDate: LocalDate? = null,
    val bestE1rmWorkoutId: String? = null,
    val bestSessionVolumeKg: Double,
    val bestVolumeDate: LocalDate? = null,
    val bestVolumeWorkoutId: String? = null,
    val repRecords: List<RepRecord>,
    val weightRepRecords: List<WeightRepRecord> = emptyList(),
    val totalSets: Int,
    val longestHoldSeconds: Int,
    val longestHoldDate: LocalDate? = null,
    val longestHoldWorkoutId: String? = null,
)

object Analytics {
    /** Warm-ups never count towards volume, PRs or muscle load. */
    private fun counts(type: SetType) = type != SetType.WARMUP

    fun toDate(millis: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    fun weekStart(date: LocalDate, firstDay: DayOfWeek): LocalDate = date.with(TemporalAdjusters.previousOrSame(firstDay))

    fun overview(
        records: List<SetRecord>,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        firstDay: DayOfWeek = DayOfWeek.MONDAY,
        weeksShown: Int = 12,
        prWindowDays: Long = 30,
        formula: OneRmFormula = OneRepMax.defaultFormula,
    ): Overview {
        val today = toDate(now, zone)
        val workoutDates = HashMap<String, LocalDate>()
        for (r in records) workoutDates.putIfAbsent(r.workoutId, toDate(r.date, zone))

        val countable = records.filter { counts(it.type) }
        val thisWeek = weekStart(today, firstDay)

        // weekly buckets (oldest first, always weeksShown long so charts keep a stable x-axis)
        val weekStarts = (weeksShown - 1 downTo 0).map { thisWeek.minusWeeks(it.toLong()) }
        val workoutsPerWeek = workoutDates.values.groupingBy { weekStart(it, firstDay) }.eachCount()
        val setsPerWeek = HashMap<LocalDate, Int>()
        val volPerWeek = HashMap<LocalDate, Double>()
        for (r in countable) {
            val ws = weekStart(toDate(r.date, zone), firstDay)
            setsPerWeek.merge(ws, 1, Int::plus)
            volPerWeek.merge(ws, r.weightKg * r.reps, Double::plus)
        }
        val weeks = weekStarts.map { WeekBucket(it, workoutsPerWeek[it] ?: 0, setsPerWeek[it] ?: 0, volPerWeek[it] ?: 0.0) }

        // streaks measured in consecutive weeks with at least one workout
        val activeWeeks = workoutsPerWeek.keys.toSortedSet()
        var longest = 0
        var run = 0
        var prev: LocalDate? = null
        for (w in activeWeeks) {
            run = if (prev != null && prev.plusWeeks(1) == w) run + 1 else 1
            if (run > longest) longest = run
            prev = w
        }
        var current = 0
        var cursor = if (activeWeeks.contains(thisWeek)) thisWeek else thisWeek.minusWeeks(1)
        while (activeWeeks.contains(cursor)) { current++; cursor = cursor.minusWeeks(1) }

        val cutoff7 = today.minusDays(6)
        val cutoff30 = today.minusDays(29)
        return Overview(
            totalWorkouts = workoutDates.size,
            totalSets = countable.size,
            totalVolumeKg = countable.sumOf { it.weightKg * it.reps },
            workoutsLast7Days = workoutDates.values.count { it >= cutoff7 },
            workoutsLast30Days = workoutDates.values.count { it >= cutoff30 },
            currentStreakWeeks = current,
            longestStreakWeeks = longest,
            weeks = weeks,
            recentPrs = personalRecordEvents(records, zone, formula).filter { it.date >= today.minusDays(prWindowDays) }
                .sortedByDescending { it.date },
        )
    }

    /**
     * Every time a session beat the exercise's previous best (heaviest weight and/or estimated 1RM).
     * The very first session of an exercise sets the baseline and is not reported as a PR.
     */
    fun personalRecordEvents(
        records: List<SetRecord>,
        zone: ZoneId = ZoneId.systemDefault(),
        formula: OneRmFormula = OneRepMax.defaultFormula,
    ): List<PrEvent> {
        val events = ArrayList<PrEvent>()
        val byExercise = records.filter { counts(it.type) && it.weightKg > 0 && it.reps > 0 }.groupBy { it.exerciseId }
        for ((exerciseId, sets) in byExercise) {
            var bestWeight = 0.0
            var bestE1rm = 0.0
            var seenAny = false
            for ((_, session) in sets.groupBy { it.workoutId }.entries.sortedBy { it.value.first().date }) {
                val topWeightSet = session.maxByOrNull { it.weightKg * 1000 + it.reps }!!
                val topE1rmSet = session.maxByOrNull { OneRepMax.estimate(it.weightKg, it.reps, formula) ?: 0.0 }!!
                val sessionE1rm = OneRepMax.estimate(topE1rmSet.weightKg, topE1rmSet.reps, formula)
                val weightPr = seenAny && topWeightSet.weightKg > bestWeight + 1e-9
                val e1rmPr = seenAny && sessionE1rm != null && sessionE1rm > bestE1rm + 1e-9
                if (weightPr || e1rmPr) {
                    val shown = if (weightPr) topWeightSet else topE1rmSet
                    events.add(
                        PrEvent(exerciseId, toDate(shown.date, zone), shown.weightKg, shown.reps,
                            OneRepMax.estimate(shown.weightKg, shown.reps, formula), weightPr, e1rmPr, shown.workoutId)
                    )
                }
                seenAny = true
                bestWeight = maxOf(bestWeight, topWeightSet.weightKg)
                if (sessionE1rm != null) bestE1rm = maxOf(bestE1rm, sessionE1rm)
            }
        }
        return events
    }

    /**
     * Hard sets per muscle in the last [days] days. Primary muscles earn 1.0 set; secondary muscles
     * not in [excludedSecondary] earn [secondaryWeight] (typically 0.5, or 0.0 for direct-only).
     */
    fun muscleSets(
        records: List<SetRecord>,
        exercises: Map<String, ExerciseEntity>,
        now: Long,
        days: Int,
        zone: ZoneId = ZoneId.systemDefault(),
        secondaryWeight: Double = 0.5,
        excludedSecondary: Set<Muscle> = emptySet(),
    ): Map<Muscle, Double> =
        muscleSetsSince(records, exercises, toDate(now, zone).minusDays((days - 1).toLong()), zone, secondaryWeight, excludedSecondary)

    /** Hard sets per muscle since the start of the current calendar week ([firstDayOfWeek]). */
    fun currentWeekMuscleSets(
        records: List<SetRecord>,
        exercises: Map<String, ExerciseEntity>,
        now: Long,
        firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
        zone: ZoneId = ZoneId.systemDefault(),
        secondaryWeight: Double = 0.5,
        excludedSecondary: Set<Muscle> = emptySet(),
    ): Map<Muscle, Double> =
        muscleSetsSince(records, exercises, weekStart(toDate(now, zone), firstDayOfWeek), zone, secondaryWeight, excludedSecondary)

    fun muscleSetsSince(
        records: List<SetRecord>,
        exercises: Map<String, ExerciseEntity>,
        cutoffDate: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
        secondaryWeight: Double = 0.5,
        excludedSecondary: Set<Muscle> = emptySet(),
    ): Map<Muscle, Double> {
        val out = HashMap<Muscle, Double>()
        for (r in records) {
            if (!counts(r.type) || toDate(r.date, zone) < cutoffDate) continue
            val ex = exercises[r.exerciseId] ?: continue
            ex.primaryMuscles.forEach { out.merge(it, 1.0, Double::plus) }
            if (secondaryWeight > 0.0) {
                ex.secondaryMuscles.forEach { m ->
                    if (m !in excludedSecondary) out.merge(m, secondaryWeight, Double::plus)
                }
            }
        }
        return out
    }

    fun exerciseStats(
        records: List<SetRecord>,
        exerciseId: String,
        zone: ZoneId = ZoneId.systemDefault(),
        formula: OneRmFormula = OneRepMax.defaultFormula,
    ): ExerciseStats {
        val mine = records.filter { it.exerciseId == exerciseId && counts(it.type) }
        val sessions = mine.groupBy { it.workoutId }.values
            .sortedBy { it.first().date }
            .map { s ->
                val topSet = s.maxWithOrNull(compareBy<SetRecord>({ it.weightKg }, { it.reps }))
                val bestE1rmPair = s.mapNotNull { r -> OneRepMax.estimate(r.weightKg, r.reps, formula)?.let { r to it } }
                    .maxByOrNull { it.second }
                SessionPoint(
                    workoutId = s.first().workoutId,
                    date = toDate(s.first().date, zone),
                    topWeightKg = topSet?.weightKg ?: 0.0,
                    topWeightReps = topSet?.reps ?: 0,
                    bestE1rmKg = bestE1rmPair?.second,
                    bestE1rmWeightKg = bestE1rmPair?.first?.weightKg ?: 0.0,
                    bestE1rmReps = bestE1rmPair?.first?.reps ?: 0,
                    volumeKg = s.sumOf { it.weightKg * it.reps },
                    totalReps = s.sumOf { it.reps },
                    sets = s.size,
                    totalSeconds = s.sumOf { it.durationSec },
                )
            }
        val repRecords = mine.filter { it.weightKg > 0 && it.reps > 0 }
            .groupBy { it.reps }
            .map { (reps, sets) ->
                val best = sets.maxByOrNull { it.weightKg }!!
                RepRecord(
                    reps = reps,
                    weightKg = best.weightKg,
                    date = toDate(best.date, zone),
                    workoutId = best.workoutId,
                    e1rmKg = OneRepMax.estimate(best.weightKg, reps, formula),
                    volumeKg = best.weightKg * reps,
                )
            }
            .sortedBy { it.reps }
        val weightRepRecords = mine.filter { it.reps > 0 }
            .groupBy { Math.round(it.weightKg * 100.0) / 100.0 }
            .map { (_, sets) ->
                val best = sets.maxByOrNull { it.reps }!!
                WeightRepRecord(
                    weightKg = best.weightKg,
                    reps = best.reps,
                    date = toDate(best.date, zone),
                    workoutId = best.workoutId,
                )
            }
            .sortedWith(compareByDescending<WeightRepRecord> { it.weightKg }.thenByDescending { it.reps })

        val heaviestSet = mine.filter { it.weightKg > 0 }.maxWithOrNull(compareBy<SetRecord>({ it.weightKg }, { it.reps }))
        val bestE1rmSession = sessions.filter { it.bestE1rmKg != null }.maxByOrNull { it.bestE1rmKg!! }
        val bestVolumeSession = sessions.filter { it.volumeKg > 0 }.maxByOrNull { it.volumeKg }
        val longestHoldSet = mine.filter { it.durationSec > 0 }.maxByOrNull { it.durationSec }

        return ExerciseStats(
            sessions = sessions,
            heaviestKg = heaviestSet?.weightKg ?: 0.0,
            heaviestReps = heaviestSet?.reps ?: 0,
            heaviestDate = heaviestSet?.let { toDate(it.date, zone) },
            heaviestWorkoutId = heaviestSet?.workoutId,
            bestE1rmKg = bestE1rmSession?.bestE1rmKg,
            bestE1rmWeightKg = bestE1rmSession?.bestE1rmWeightKg ?: 0.0,
            bestE1rmReps = bestE1rmSession?.bestE1rmReps ?: 0,
            bestE1rmDate = bestE1rmSession?.date,
            bestE1rmWorkoutId = bestE1rmSession?.workoutId,
            bestSessionVolumeKg = bestVolumeSession?.volumeKg ?: 0.0,
            bestVolumeDate = bestVolumeSession?.date,
            bestVolumeWorkoutId = bestVolumeSession?.workoutId,
            repRecords = repRecords,
            weightRepRecords = weightRepRecords,
            totalSets = mine.size,
            longestHoldSeconds = longestHoldSet?.durationSec ?: 0,
            longestHoldDate = longestHoldSet?.let { toDate(it.date, zone) },
            longestHoldWorkoutId = longestHoldSet?.workoutId,
        )
    }
}
