package com.naryzach.ironlog.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.naryzach.ironlog.IronLogApp
import com.naryzach.ironlog.MainActivity
import com.naryzach.ironlog.R
import com.naryzach.ironlog.data.db.WorkoutFull
import java.util.concurrent.TimeUnit

/**
 * Schedules a one-shot reminder if an active workout has been left running without any changes
 * for longer than the user's configured idle timeout.
 */
object StaleWorkoutReminder {
    const val NOTIFICATION_ID = 4202
    const val CHANNEL_ID = "workout_reminder"
    private const val WORK_NAME = "stale_workout_reminder"
    private const val PREFS = "ironlog_stale_workout"

    private const val KEY_WORKOUT_ID = "workout_id"
    private const val KEY_SIGNATURE = "signature"
    private const val KEY_LAST_TOUCHED = "last_touched_at"
    private const val KEY_NOTIFIED_FOR = "notified_for_touched_at"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Forgotten workout reminder",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = "Reminds you when a workout has been left running without activity"
                },
            )
        }
    }

    /** Deterministic fingerprint of the workout's editable content so process restarts don't reset the idle clock. */
    internal fun workoutSignature(w: WorkoutFull): String = buildString {
        append(w.workout.id).append('|').append(w.workout.name).append('|').append(w.workout.notes)
        for (e in w.orderedEntries) {
            append(';').append(e.entry.id).append(':').append(e.entry.exerciseId)
                .append(':').append(e.entry.position).append(':').append(e.entry.notes)
                .append(':').append(e.entry.supersetId).append(':').append(e.entry.restSeconds)
            for (s in e.orderedSets) {
                append(',').append(s.id).append(':').append(s.weightKg).append(':')
                    .append(s.reps).append(':').append(s.durationSec).append(':')
                    .append(s.completed).append(':').append(s.completedAt).append(':')
                    .append(s.type.name).append(':').append(s.rpe)
            }
        }
    }

    internal fun baselineActivityTime(w: WorkoutFull): Long {
        val latestCompleted = w.entries.asSequence()
            .flatMap { it.sets.asSequence() }
            .mapNotNull { it.completedAt }
            .maxOrNull() ?: 0L
        return maxOf(w.workout.startedAt, latestCompleted)
    }

    fun sync(context: Context, workout: WorkoutFull?, enabled: Boolean, timeoutMinutes: Int) {
        val appContext = context.applicationContext
        if (workout == null || workout.workout.finishedAt != null || !enabled) {
            cancel(appContext)
            return
        }

        val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val sig = workoutSignature(workout)
        val storedId = prefs.getString(KEY_WORKOUT_ID, null)
        val storedSig = prefs.getString(KEY_SIGNATURE, null)
        var lastTouched = prefs.getLong(KEY_LAST_TOUCHED, 0L)
        var notifiedFor = prefs.getLong(KEY_NOTIFIED_FOR, 0L)

        when {
            storedId != workout.workout.id -> {
                lastTouched = baselineActivityTime(workout)
                notifiedFor = 0L
                prefs.edit()
                    .putString(KEY_WORKOUT_ID, workout.workout.id)
                    .putString(KEY_SIGNATURE, sig)
                    .putLong(KEY_LAST_TOUCHED, lastTouched)
                    .putLong(KEY_NOTIFIED_FOR, 0L)
                    .apply()
                dismissNotification(appContext)
            }
            storedSig != sig -> {
                // Workout was modified by the user — reset the idle clock and clear any previous reminder
                lastTouched = now
                notifiedFor = 0L
                prefs.edit()
                    .putString(KEY_SIGNATURE, sig)
                    .putLong(KEY_LAST_TOUCHED, lastTouched)
                    .putLong(KEY_NOTIFIED_FOR, 0L)
                    .apply()
                dismissNotification(appContext)
            }
            lastTouched <= 0L -> {
                lastTouched = baselineActivityTime(workout)
                prefs.edit().putLong(KEY_LAST_TOUCHED, lastTouched).apply()
            }
        }

        if (notifiedFor == lastTouched && notifiedFor > 0L) {
            // Already reminded for this idle period
            return
        }

        val delayMs = (lastTouched + timeoutMinutes.coerceAtLeast(15) * 60_000L - now).coerceAtLeast(0L)
        schedule(appContext, delayMs)
    }

    internal fun schedule(context: Context, delayMs: Long) {
        val request = OneTimeWorkRequestBuilder<StaleWorkoutWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        WorkManager.getInstance(appContext).cancelUniqueWork(WORK_NAME)
        dismissNotification(appContext)
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    internal fun dismissNotification(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
    }

    internal fun lastTouchedOrBaseline(context: Context, workout: WorkoutFull): Long {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val storedId = prefs.getString(KEY_WORKOUT_ID, null)
        val storedTime = prefs.getLong(KEY_LAST_TOUCHED, 0L)
        return if (storedId == workout.workout.id && storedTime > 0L) storedTime else baselineActivityTime(workout)
    }

    internal fun isNotifiedFor(context: Context, touchedAt: Long): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return touchedAt > 0L && prefs.getLong(KEY_NOTIFIED_FOR, 0L) == touchedAt
    }

    internal fun markNotified(context: Context, workoutId: String, touchedAt: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_WORKOUT_ID, workoutId)
            .putLong(KEY_LAST_TOUCHED, touchedAt)
            .putLong(KEY_NOTIFIED_FOR, touchedAt)
            .apply()
    }

    /**
     * How much longer a set timer that has been running for [runningMs] counts as using the workout, or null when it
     * doesn't (any more): one that has run for the whole reminder time [thresholdMs] has been forgotten.
     */
    internal fun timerGraceMs(runningMs: Long?, thresholdMs: Long): Long? =
        runningMs?.let { thresholdMs - it }?.takeIf { it > 5_000L }

    internal fun formatIdle(idleMs: Long): String {
        val totalMinutes = (idleMs / 60_000L).coerceAtLeast(1L)
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return when {
            hours == 0L -> "$mins min"
            mins == 0L -> if (hours == 1L) "1 hour" else "$hours hours"
            else -> "${hours}h ${mins}m"
        }
    }

    internal fun postNotification(context: Context, workoutId: String, workoutName: String, idleMs: Long) {
        ensureChannel(context)
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(WorkoutNotifications.EXTRA_WORKOUT_ID, workoutId)
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            open,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val name = workoutName.ifBlank { "Your workout" }
        val idleText = formatIdle(idleMs)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_workout)
            .setContentTitle("Workout still running")
            .setContentText("$name hasn't been updated in $idleText. Tap to open or finish it.")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("$name hasn't been updated in $idleText. Tap to jump back in or finish it."),
            )
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification)
    }
}

class StaleWorkoutWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = (applicationContext as IronLogApp).container
        val settings = c.settings.current()
        if (!settings.staleWorkoutReminder) {
            StaleWorkoutReminder.dismissNotification(applicationContext)
            return Result.success()
        }
        val activeId = c.workouts.activeId()
        if (activeId == null) {
            StaleWorkoutReminder.dismissNotification(applicationContext)
            return Result.success()
        }
        val full = c.workouts.get(activeId)
        if (full == null || full.workout.finishedAt != null) {
            StaleWorkoutReminder.dismissNotification(applicationContext)
            return Result.success()
        }

        val thresholdMs = settings.staleWorkoutMinutes.coerceAtLeast(15) * 60_000L

        // A rest countdown ends by itself, so while one runs the workout is in use.
        if (c.restTimer.state.value != null) {
            StaleWorkoutReminder.schedule(applicationContext, thresholdMs)
            return Result.success()
        }
        // A set timer doesn't end by itself: a forgotten one must not hold the reminder off for good.
        val timerRunningMs = c.stopwatch.state.value?.let { SystemClock.elapsedRealtime() - it.startedAt }
        val timerGrace = StaleWorkoutReminder.timerGraceMs(timerRunningMs, thresholdMs)
        if (timerGrace != null) {
            StaleWorkoutReminder.schedule(applicationContext, timerGrace)
            return Result.success()
        }

        val lastTouched = StaleWorkoutReminder.lastTouchedOrBaseline(applicationContext, full)
        val idleMs = (System.currentTimeMillis() - lastTouched).coerceAtLeast(0L)
        if (idleMs < thresholdMs - 5_000L) {
            StaleWorkoutReminder.schedule(applicationContext, (thresholdMs - idleMs).coerceAtLeast(5_000L))
            return Result.success()
        }
        if (StaleWorkoutReminder.isNotifiedFor(applicationContext, lastTouched)) {
            return Result.success()
        }

        StaleWorkoutReminder.markNotified(applicationContext, full.workout.id, lastTouched)
        StaleWorkoutReminder.postNotification(applicationContext, full.workout.id, full.workout.name, idleMs)
        return Result.success()
    }
}
