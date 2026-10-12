package com.ryang.ironlog

import android.app.Application
import android.content.Context
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import com.ryang.ironlog.data.backup.BackupManager
import com.ryang.ironlog.data.db.AppDatabase
import com.ryang.ironlog.data.io.DataManager
import com.ryang.ironlog.data.repo.ExerciseRepository
import com.ryang.ironlog.data.repo.RoutineRepository
import com.ryang.ironlog.data.repo.WorkoutRepository
import com.ryang.ironlog.data.settings.SecretStore
import com.ryang.ironlog.data.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Hand-rolled dependency container: one instance of everything, created with the process. */
class AppContainer(context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val db: AppDatabase = AppDatabase.build(context)
    val settings = SettingsRepository(context)
    val secrets = SecretStore(context)
    val exercises = ExerciseRepository(context, db.exerciseDao(), settings)
    val workouts = WorkoutRepository(db) { settings.current().previousFromSameWorkout }
    val routines = RoutineRepository(db)
    val dataManager = DataManager(
        context, db, settings,
        appVersion = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty(),
    )
    val backups = BackupManager(context, dataManager, settings, secrets)
    val restTimer = RestTimer(context, appScope)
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
        container.appScope.launch {
            container.exercises.syncBuiltIns()
            container.backups.applySchedule(container.settings.currentBackup())
        }
    }
}
