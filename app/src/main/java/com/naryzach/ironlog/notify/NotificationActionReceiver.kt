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
import kotlinx.coroutines.launch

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
                }
            } finally {
                pending.finish()
            }
        }
    }
}

/** Logging a set without opening the app. */
object QuickLog {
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
        val filled = SetFill.fill(next.set, SetFill.placeholder(next.index, ordered, previous), exercise?.trackType ?: TrackType.WEIGHT_REPS)
        c.workouts.setCompleted(filled, true)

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
