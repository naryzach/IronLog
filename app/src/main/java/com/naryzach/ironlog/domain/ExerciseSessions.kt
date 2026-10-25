package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.db.SetEntity
import com.naryzach.ironlog.data.db.WorkoutFull
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One set of a past session with its estimated one-rep max (null for warm-ups, timed sets and high-rep sets). */
data class SessionSet(val set: SetEntity, val e1rmKg: Double?)

/** One time you did an exercise: which workout it was in, when, what you did and any note you left on it. */
data class ExerciseSession(
    val workoutId: String,
    val workoutName: String,
    val startedAt: Long,
    val date: LocalDate,
    val sets: List<SessionSet>,
    val note: String,
) {
    /** Heaviest estimated 1RM of the session, if any set has one. */
    val bestE1rmKg: Double? get() = sets.mapNotNull { it.e1rmKg }.maxOrNull()
    val volumeKg: Double get() = sets.filter { it.set.type != SetType.WARMUP }.sumOf { it.set.weightKg * it.set.reps }
}

object ExerciseSessions {
    /**
     * Every finished session of [exerciseId] that falls in [timeframe], newest first. Only sets that were
     * completed count; a workout that did the exercise twice yields one session with all of its sets.
     */
    fun of(
        workouts: List<WorkoutFull>,
        exerciseId: String,
        timeframe: Timeframe = Timeframe(),
        today: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault(),
        formula: OneRmFormula = OneRepMax.defaultFormula,
    ): List<ExerciseSession> = workouts.mapNotNull { w ->
        val entries = w.orderedEntries.filter { it.entry.exerciseId == exerciseId }
        val done = entries.flatMap { it.orderedSets }.filter { it.completed }
        if (done.isEmpty()) return@mapNotNull null
        val date = Instant.ofEpochMilli(w.workout.startedAt).atZone(zone).toLocalDate()
        if (!timeframe.contains(date, today)) return@mapNotNull null
        ExerciseSession(
            workoutId = w.workout.id,
            workoutName = w.workout.name,
            startedAt = w.workout.startedAt,
            date = date,
            sets = done.map { SessionSet(it, if (it.type == SetType.WARMUP) null else OneRepMax.estimate(it.weightKg, it.reps, formula)) },
            note = entries.map { it.entry.notes.trim() }.filter { it.isNotEmpty() }.joinToString("\n"),
        )
    }.sortedByDescending { it.startedAt }
}
