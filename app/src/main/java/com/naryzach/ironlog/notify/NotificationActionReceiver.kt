package com.naryzach.ironlog.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.naryzach.ironlog.AppContainer
import com.naryzach.ironlog.IronLogApp
import com.naryzach.ironlog.data.TrackType
import com.naryzach.ironlog.domain.SetFill
import com.naryzach.ironlog.domain.Supersets
import com.naryzach.ironlog.domain.WorkoutProgress
import com.naryzach.ironlog.data.SetType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** The buttons on the workout notification. */
class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == WorkoutNotifications.ACTION_DISMISSED) {
            // swiped away (Android 14 allows that for these): put it straight back while the workout is still going
            WorkoutService.repost()
            return
        }
        val container = (context.applicationContext as IronLogApp).container
        val pending = goAsync()
        container.appScope.launch {
            try {
                when (intent.action) {
                    WorkoutNotifications.ACTION_COMPLETE -> QuickLog.completeNextSet(container)
                    WorkoutNotifications.ACTION_SKIP_REST -> container.restTimer.stop()
                    WorkoutNotifications.ACTION_START_TIMER -> QuickLog.startTimer(container)
                    WorkoutNotifications.ACTION_STOP_TIMER -> QuickLog.stopTimer(container)
                }
            } finally {
                pending.finish()
            }
        }
    }
}

/** Logging a set without opening the app. */
object QuickLog {
    /** Starts the stopwatch for the set up next, if it is a timed one; the time to beat is last time's, as in the app. */
    suspend fun startTimer(c: AppContainer) {
        val workoutId = c.workouts.activeId() ?: return
        val full = c.workouts.get(workoutId) ?: return
        val next = WorkoutProgress.next(full.orderedEntries) ?: return
        val exerciseId = next.entry.entry.exerciseId
        if (c.exercises.get(exerciseId)?.trackType != TrackType.DURATION) return
        val previous = c.workouts.previousSets(exerciseId, workoutId)
        val aim = next.set.durationSec.takeIf { it > 0 }
            ?: SetFill.placeholder(next.index, next.entry.orderedSets, previous)?.durationSec ?: 0
        c.stopwatch.start(workoutId, next.set.id, aim)
    }

    /** Stops the stopwatch and writes the time it counted into its set (without ticking the set), as Stop does in the app. */
    suspend fun stopTimer(c: AppContainer) {
        val running = c.stopwatch.state.value ?: return
        if (running.frozenSec != null) return // already being saved
        val seconds = c.stopwatch.freeze()
        try {
            val set = c.workouts.get(running.workoutId)?.entries?.flatMap { it.sets }?.firstOrNull { it.id == running.setId }
            if (set != null && seconds > 0 && !set.completed) {
                c.workouts.updateSet(set.copy(durationSec = seconds))
                // hold the count until the set shows it, so nothing flashes its old value in between
                withTimeoutOrNull(1_000) {
                    c.workouts.observe(running.workoutId).first { w ->
                        w?.entries?.any { e -> e.sets.any { it.id == set.id && it.durationSec == seconds } } == true
                    }
                }
            }
        } finally {
            c.stopwatch.stop()
        }
    }

    /**
     * Ticks off the set that is up next, taking last time's numbers for anything left empty, and starts the rest
     * timer by the same rules as ticking it in the app (a superset rests after each full round).
     */
    suspend fun completeNextSet(c: AppContainer) {
        val workoutId = c.workouts.activeId() ?: return
        val full = c.workouts.get(workoutId) ?: return
        val entries = full.orderedEntries
        val next = WorkoutProgress.next(entries) ?: return
        val exercise = c.exercises.get(next.entry.entry.exerciseId)
        val previous = c.workouts.previousSets(next.entry.entry.exerciseId, workoutId)
        val ordered = next.entry.orderedSets
        // a stopwatch running for this very set stops here and keeps the time it counted, as ticking it in the app does
        val running = c.stopwatch.state.value
        val timed = running != null && running.workoutId == workoutId && running.setId == next.set.id
        var base = next.set
        if (timed) {
            val seconds = c.stopwatch.freeze()
            if (seconds > 0) base = base.copy(durationSec = seconds)
        }
        val filled = SetFill.fill(base, SetFill.placeholder(next.index, ordered, previous), exercise?.trackType ?: TrackType.WEIGHT_REPS)
        try {
            c.workouts.setCompleted(filled, true)
            // the screen's own watcher drops the stopwatch once the ticked set shows; this covers it not being open
            if (timed) withTimeoutOrNull(1_000) { c.workouts.observe(workoutId).first { w -> w?.entries?.any { e -> e.sets.any { it.id == next.set.id && it.completed } } == true } }
        } finally {
            if (timed) c.stopwatch.stop()
        }

        val cfg = c.settings.current()
        if (cfg.autoStartRest && next.set.type != SetType.WARMUP) {
            val after = entries.map { e ->
                if (e.entry.id == next.entry.entry.id) e.copy(sets = e.sets.map { if (it.id == next.set.id) filled.copy(completed = true) else it }) else e
            }
            val run = Supersets.runOf(after, next.entry.entry.id)
            if (run == null || Supersets.roundComplete(run, next.entry.entry.id)) {
                c.restTimer.start(next.entry.entry.restSeconds ?: cfg.defaultRestSeconds)
            }
        }
    }
}
