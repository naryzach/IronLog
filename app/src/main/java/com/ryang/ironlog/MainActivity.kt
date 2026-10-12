package com.ryang.ironlog

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.ryang.ironlog.data.settings.AppSettings
import com.ryang.ironlog.notify.WorkoutNotifications
import com.ryang.ironlog.notify.WorkoutService
import com.ryang.ironlog.ui.AppNav
import com.ryang.ironlog.ui.components.LocalPlateColors
import com.ryang.ironlog.ui.theme.IronLogTheme
import com.ryang.ironlog.ui.theme.appearance
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    /** The workout a tap on the notification asked for, until the navigation has shown it. */
    private val openWorkout = MutableStateFlow<String?>(null)

    private val askForNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as IronLogApp).container
        if (savedInstanceState == null) openWorkout.value = intent.getStringExtra(WorkoutNotifications.EXTRA_WORKOUT_ID)

        // Asking when a workout starts, rather than at install, means the person knows what the notification is for.
        lifecycleScope.launch {
            combine(container.workouts.activeWorkout.map { it != null }, container.settings.settings.map { it.workoutNotification }) { active, on -> active && on }
                .distinctUntilChanged()
                .collect { wanted -> if (wanted) requestNotificationPermissionOnce() }
        }

        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            CompositionLocalProvider(LocalPlateColors provides settings.plateColors) {
                IronLogTheme(settings.appearance()) { AppNav(openWorkout, onOpenHandled = { openWorkout.value = null }) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(WorkoutNotifications.EXTRA_WORKOUT_ID)?.let { openWorkout.value = it }
    }

    override fun onStart() {
        super.onStart()
        // if the service could not start earlier (the app was in the background), this is the moment it can
        lifecycleScope.launch {
            val container = (application as IronLogApp).container
            val wanted = container.workouts.activeId() != null && container.settings.current().workoutNotification
            if (wanted) WorkoutService.sync(this@MainActivity, true)
        }
    }

    private suspend fun requestNotificationPermissionOnce() {
        if (Build.VERSION.SDK_INT < 33) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        val prefs = getSharedPreferences("ironlog_prefs", MODE_PRIVATE)
        val asked = prefs.getInt("notification_asks", 0)
        if (asked >= 2) return // Android stops showing the prompt after two refusals anyway
        prefs.edit().putInt("notification_asks", asked + 1).apply()
        askForNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
