package com.naryzach.ironlog.notify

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
import com.naryzach.ironlog.AppContainer
import com.naryzach.ironlog.IronLogApp
import com.naryzach.ironlog.MainActivity
import com.naryzach.ironlog.R
import com.naryzach.ironlog.data.db.WorkoutFull
import com.naryzach.ironlog.data.displayName
import com.naryzach.ironlog.data.equipmentLabel
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.domain.SetFill
import com.naryzach.ironlog.domain.WorkoutProgress
import com.naryzach.ironlog.ui.components.Fmt
import com.naryzach.ironlog.ui.workout.setText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Keeps an ongoing notification up while a workout is in progress: tap it to get back to the workout, use its
 * "Complete set" button to log the next set without opening the app, and (if turned on) watch the rest countdown.
 * It is a foreground service so the notification stays correct, and goes away, with the workout.
 */
class WorkoutService : Service() {
    private var scope: CoroutineScope? = null
    private var foreground = false

    /** Bumped to make the notification render again even though nothing about the workout changed. */
    private val refresh = MutableStateFlow(0)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        WorkoutNotifications.ensureChannel(this)
        instance = this
        if (!foreground) {
            // a foreground service has to show something straight away: the last real content, so even this first
            // moment has the up-next set, the buttons and the workout's own clock rather than a bare placeholder
            foreground = true
            show(WorkoutNotifications.lastKnown(this))
        }
        // Every start (the app opening, the system restarting us) renders again. Posting the placeholder and then
        // waiting for the workout to change is what used to leave a bare, freshly-started timer on screen.
        refresh.value++
        if (scope == null) {
            val s = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            scope = s
            s.launch { keepObserving((application as IronLogApp).container) }
        }
        // if the system stops the process while a workout is going, bring the notification back
        return START_STICKY
    }

    private fun show(n: Notification) {
        if (Build.VERSION.SDK_INT >= 34) {
            ServiceCompat.startForeground(this, WorkoutNotifications.ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(WorkoutNotifications.ID, n)
        }
    }

    /** Re-posts the notification, e.g. after it was swiped away (Android 14 lets people dismiss these). */
    private fun repost() { refresh.value++ }

    private suspend fun keepObserving(c: AppContainer) {
        while (true) {
            try {
                observe(c)
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                delay(2_000) // a hiccup reading the database must not leave the notification frozen
            }
        }
    }

    private suspend fun observe(c: AppContainer) {
        val workout = c.workouts.activeWorkout.map { it?.id }.distinctUntilChanged()
            .flatMapLatest { id -> if (id == null) flowOf(null) else c.workouts.observe(id) }
        val restEnd = c.restTimer.state.map { it?.endsAtWall }.distinctUntilChanged()
        var lastRememberedKey: String? = null
        combine(workout, restEnd, c.settings.settings, refresh) { w, rest, s, _ -> Triple(w, rest, s) }.collectLatest { (w, rest, s) ->
            if (w == null || w.workout.finishedAt != null || !s.workoutNotification) {
                WorkoutNotifications.forget(this@WorkoutService)
                foreground = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return@collectLatest
            }
            val elapsedMs = (System.currentTimeMillis() - w.workout.startedAt).coerceAtLeast(0L)
            val plan = plan(c, w, rest, s, elapsedMs)
            val currentKey = "${w.workout.id}:${plan.title}:${plan.text}:${plan.canCompleteSet}"
            if (lastRememberedKey != currentKey) {
                lastRememberedKey = currentKey
                WorkoutNotifications.remember(this@WorkoutService, w.workout.id, w.workout.name, plan)
            }
            val n = WorkoutNotifications.build(this@WorkoutService, w.workout.id, w.workout.name, plan)
            getSystemService(NotificationManager::class.java).notify(WorkoutNotifications.ID, n)

            // The elapsed time in the expanded notification is in whole minutes, so the only thing that has to wake
            // this up on its own is the next minute. (Anything else - a set ticked, the rest starting or ending, a
            // setting - arrives as a new emission, which cancels this wait and renders again straight away.)
            delay(NotificationPlanner.millisToNextMinute(elapsedMs) + 250L)
            refresh.value++
        }
    }

    private suspend fun plan(c: AppContainer, w: WorkoutFull, restEndsAt: Long?, s: AppSettings, elapsedMs: Long): NotificationPlan {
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
        return NotificationPlanner.plan(w.workout.name, NotificationPlanner.elapsedLabel(elapsedMs), up, restEndsAt, s.notificationRest)
    }

    override fun onDestroy() {
        scope?.cancel()
        scope = null
        foreground = false
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile private var instance: WorkoutService? = null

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

        /** Puts the notification back up if the person swiped it away. */
        fun repost() { instance?.repost() }
    }
}

object WorkoutNotifications {
    const val ID = 4201
    const val CHANNEL = "workout"
    const val EXTRA_WORKOUT_ID = "open_workout_id"
    const val ACTION_COMPLETE = "com.naryzach.ironlog.action.COMPLETE_SET"
    const val ACTION_SKIP_REST = "com.naryzach.ironlog.action.SKIP_REST"
    const val ACTION_DISMISSED = "com.naryzach.ironlog.action.NOTIFICATION_DISMISSED"

    private const val PREFS = "ironlog_notification"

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

    // ---- the last real content, so a restart never has to show a bare placeholder ------------------

    /** Remembers the plan (never the rest countdown, whose time would be stale) for the next time the service starts. */
    fun remember(context: Context, workoutId: String, name: String, plan: NotificationPlan) {
        if (plan.restEndsAt != null) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("workoutId", workoutId).putString("name", name)
            .putString("title", plan.title).putString("text", plan.text)
            .putString("bigTitle", plan.bigTitle).putString("bigText", plan.bigText)
            .putString("subText", plan.subText)
            .putBoolean("canComplete", plan.canCompleteSet)
            .apply()
    }

    fun forget(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    /** The notification as it was last drawn for the workout in progress. */
    fun lastKnown(context: Context): Notification {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val name = p.getString("name", null) ?: "Workout"
        val plan = NotificationPlan(
            title = p.getString("title", null) ?: name,
            text = p.getString("text", null).orEmpty(),
            bigTitle = p.getString("bigTitle", null) ?: name,
            bigText = p.getString("bigText", null).orEmpty(),
            subText = p.getString("subText", null),
            restEndsAt = null,
            canCompleteSet = p.getBoolean("canComplete", false),
            canSkipRest = false,
        )
        return build(context, p.getString("workoutId", null), name, plan)
    }

    fun build(context: Context, workoutId: String?, name: String, plan: NotificationPlan): Notification {
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (workoutId != null) putExtra(EXTRA_WORKOUT_ID, workoutId)
        }
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val resting = plan.restEndsAt != null
        val bigStyle = NotificationCompat.BigTextStyle()
            .setBigContentTitle(plan.bigTitle.ifBlank { name })
            .bigText(plan.bigText)
        plan.subText?.let { bigStyle.setSummaryText(it) }

        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_workout)
            .setContentTitle(plan.title.ifBlank { name })
            .setContentText(plan.text)
            .setStyle(bigStyle)
            .setContentIntent(PendingIntent.getActivity(context, 0, open, flags))
            .setDeleteIntent(action(context, ACTION_DISMISSED, 3))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            // no clock at all, except the rest countdown while resting: a workout timer here only ever confused
            .setShowWhen(resting)
            .setUsesChronometer(resting)
        if (resting) builder.setWhen(plan.restEndsAt!!).setChronometerCountDown(true)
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
