package com.ryang.ironlog.notify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.ryang.ironlog.AppContainer
import com.ryang.ironlog.IronLogApp
import com.ryang.ironlog.MainActivity
import com.ryang.ironlog.R
import com.ryang.ironlog.data.db.WorkoutFull
import com.ryang.ironlog.data.displayName
import com.ryang.ironlog.data.equipmentLabel
import com.ryang.ironlog.data.settings.AppSettings
import com.ryang.ironlog.domain.SetFill
import com.ryang.ironlog.domain.WorkoutProgress
import com.ryang.ironlog.ui.workout.setText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Keeps an ongoing notification up while a workout is in progress: tap it to get back to the workout, use its
 * "Complete set" button to log the next set without opening the app, and (if turned on) watch the rest countdown.
 * It is a foreground service so the notification stays correct, and goes away, with the workout.
 */
class WorkoutService : Service() {
    private var scope: CoroutineScope? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        WorkoutNotifications.ensureChannel(this)
        // a foreground service must show something straight away; the real content replaces it a moment later
        show(WorkoutNotifications.build(this, null, "Workout in progress", NotificationPlan("Workout in progress", "", System.currentTimeMillis(), false, false, false)))
        if (scope == null) {
            val s = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            scope = s
            s.launch { observe((application as IronLogApp).container) }
        }
        return START_NOT_STICKY
    }

    private fun show(n: Notification) {
        if (Build.VERSION.SDK_INT >= 34) {
            ServiceCompat.startForeground(this, WorkoutNotifications.ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(WorkoutNotifications.ID, n)
        }
    }

    private suspend fun observe(c: AppContainer) {
        val workout = c.workouts.activeWorkout.map { it?.id }.distinctUntilChanged()
            .flatMapLatest { id -> if (id == null) flowOf(null) else c.workouts.observe(id) }
        val restEnd = c.restTimer.state.map { it?.endsAtWall }.distinctUntilChanged()
        combine(workout, restEnd, c.settings.settings) { w, rest, s -> Triple(w, rest, s) }.collectLatest { (w, rest, s) ->
            if (w == null || w.workout.finishedAt != null || !s.workoutNotification) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return@collectLatest
            }
            val plan = plan(c, w, rest, s)
            val n = WorkoutNotifications.build(this@WorkoutService, w.workout.id, w.workout.name, plan)
            getSystemService(NotificationManager::class.java).notify(WorkoutNotifications.ID, n)
        }
    }

    private suspend fun plan(c: AppContainer, w: WorkoutFull, restEndsAt: Long?, s: AppSettings): NotificationPlan {
        val next = WorkoutProgress.next(w.orderedEntries)
        val up = next?.let { n ->
            val id = n.entry.entry.exerciseId
            val ex = c.exercises.get(id)
            val previous = c.workouts.previousSets(id, w.workout.id)
            val suggestion = SetFill.fill(n.set, SetFill.placeholder(n.index, n.entry.orderedSets, previous), ex?.trackType)
            UpNext(
                exercise = ex?.displayName ?: "Exercise", equipment = ex?.equipmentLabel,
                setNumber = n.index + 1, setCount = n.setCount,
                suggestion = if (SetFill.isBlank(suggestion)) null else ex?.let { setText(suggestion, it.trackType, s.unit) },
            )
        }
        return NotificationPlanner.plan(w.workout.name, w.workout.startedAt, up, restEndsAt, s.notificationRest)
    }

    override fun onDestroy() {
        scope?.cancel()
        scope = null
        super.onDestroy()
    }

    companion object {
        /** Starts or stops the service to match whether a workout is in progress. Safe to call any time. */
        fun sync(context: Context, wanted: Boolean) {
            val intent = Intent(context, WorkoutService::class.java)
            if (!wanted) { context.stopService(intent); return }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: Exception) {
                // Android refuses to start a foreground service while the app is in the background; it starts the next time the app opens
            }
        }
    }
}

object WorkoutNotifications {
    const val ID = 4201
    const val CHANNEL = "workout"
    const val EXTRA_WORKOUT_ID = "open_workout_id"
    const val ACTION_COMPLETE = "com.ryang.ironlog.action.COMPLETE_SET"
    const val ACTION_SKIP_REST = "com.ryang.ironlog.action.SKIP_REST"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Workout in progress", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Stays up during a workout so you can get back to it or log a set"
                    setShowBadge(false)
                },
            )
        }
    }

    fun build(context: Context, workoutId: String?, name: String, plan: NotificationPlan): Notification {
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (workoutId != null) putExtra(EXTRA_WORKOUT_ID, workoutId)
        }
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_workout)
            .setContentTitle(plan.title.ifBlank { name })
            .setContentText(plan.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(plan.text))
            .setContentIntent(PendingIntent.getActivity(context, 0, open, flags))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setWhen(plan.chronometerMs)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(plan.countDown)
        if (plan.canCompleteSet) builder.addAction(0, "Complete set", action(context, ACTION_COMPLETE, 1))
        if (plan.canSkipRest) builder.addAction(0, "Skip rest", action(context, ACTION_SKIP_REST, 2))
        return builder.build()
    }

    private fun action(context: Context, action: String, code: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context, code, Intent(context, NotificationActionReceiver::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
