package com.naryzach.ironlog

import android.app.Application
import android.content.Context
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import com.naryzach.ironlog.data.backup.BackupManager
import com.naryzach.ironlog.data.db.AppDatabase
import com.naryzach.ironlog.data.io.DataManager
import com.naryzach.ironlog.data.repo.ExerciseRepository
import com.naryzach.ironlog.data.repo.ProgramRepository
import com.naryzach.ironlog.data.repo.RoutineRepository
import com.naryzach.ironlog.data.repo.WorkoutRepository
import com.naryzach.ironlog.data.settings.SecretStore
import com.naryzach.ironlog.data.settings.SettingsRepository
import com.naryzach.ironlog.notify.StaleWorkoutReminder
import com.naryzach.ironlog.notify.WorkoutService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Hand-rolled dependency container: one instance of everything, created with the process. */
class AppContainer(context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val db: AppDatabase = AppDatabase.build(context)
    val settings = SettingsRepository(context)
    val secrets = SecretStore(context)
    val exercises = ExerciseRepository(context, db.exerciseDao(), settings)
    val workouts = WorkoutRepository(db, { settings.current().previousFromSameWorkout }, { settings.current() })
    val routines = RoutineRepository(db)
    val programs = ProgramRepository(db, settings)
    val routineImporter = com.naryzach.ironlog.data.io.RoutineImporter(db)
    val dataManager = DataManager(
        context, db, settings,
        appVersion = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty(),
    )
    val backups = BackupManager(context, dataManager, settings, secrets)
    val restTimer = RestTimer(context, appScope)
    val stopwatch = SetStopwatch(context, appScope)
    val wearSync = com.naryzach.ironlog.wear.WearSyncManager(context, this)
}

class IronLogApp : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    /** Coil needs a decoder registered before it can play animated GIFs. */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components {
            if (Build.VERSION.SDK_INT >= 28) add(ImageDecoderDecoder.Factory()) else add(GifDecoder.Factory())
        }
        .crossfade(true)
        .build()

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.wearSync.start()
        container.appScope.launch {
            container.exercises.syncBuiltIns()
            container.programs.loadIntoCatalog()
            container.backups.applySchedule(container.settings.currentBackup())
        }
        // a stopwatch belongs to the workout it was started in: when that one ends (here, or from the watch) it stops
        container.appScope.launch {
            container.workouts.activeWorkout.map { it?.id }.distinctUntilChanged().collect { activeId ->
                val running = container.stopwatch.state.value
                if (running != null && running.workoutId != activeId) container.stopwatch.stop()
            }
        }
        // the ongoing notification follows the workout in progress (and the setting that turns it off)
        container.appScope.launch {
            combine(container.workouts.activeWorkout.map { it != null }, container.settings.settings.map { it.workoutNotification }) { active, on -> active && on }
                .distinctUntilChanged()
                .collect { wanted -> WorkoutService.sync(this@IronLogApp, wanted) }
        }
        // forgotten workout reminder: schedules a one-shot alert if the active workout goes untouched
        @OptIn(ExperimentalCoroutinesApi::class)
        container.appScope.launch {
            val activeFull = container.workouts.activeWorkout
                .map { it?.id }
                .distinctUntilChanged()
                .flatMapLatest { id -> if (id == null) flowOf(null) else container.workouts.observe(id) }
            val reminderCfg = container.settings.settings
                .map { it.staleWorkoutReminder to it.staleWorkoutMinutes }
                .distinctUntilChanged()
            combine(activeFull, reminderCfg) { workout, (enabled, minutes) -> Triple(workout, enabled, minutes) }
                .collect { (workout, enabled, minutes) ->
                    StaleWorkoutReminder.sync(this@IronLogApp, workout, enabled, minutes)
                }
        }
    }
}
