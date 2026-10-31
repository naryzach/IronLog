package com.naryzach.ironlog.wear

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.naryzach.ironlog.wear.sensor.HeartRateSensorManager
import com.naryzach.ironlog.wear.ui.WearFocusApp
import com.naryzach.ironlog.wear.ui.WearFocusViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: WearFocusViewModel by viewModels()

    private val requestSensorPermission = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        // The screen is already started by the time the answer arrives, so the sensor has to be started now
        if (results.values.any { it }) viewModel.syncHeartRate()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (viewModel.heartRateManager.isSensorAvailable && !viewModel.heartRateManager.hasPermission) {
            requestSensorPermission.launch(HeartRateSensorManager.PERMISSIONS)
        }

        // Keep the screen on only while a workout is in progress so the watch stays glanceable between sets;
        // otherwise let it time out normally.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.workoutState
                    .map { it.hasActiveWorkout && !it.isAllDone }
                    .distinctUntilChanged()
                    .collect { keepOn ->
                        if (keepOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
            }
        }

        setContent {
            WearFocusApp(viewModel)
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onForegroundChanged(true)
    }

    override fun onStop() {
        viewModel.onForegroundChanged(false)
        super.onStop()
    }
}
