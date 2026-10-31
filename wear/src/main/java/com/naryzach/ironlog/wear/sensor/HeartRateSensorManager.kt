package com.naryzach.ironlog.wear.sensor

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manages the optical heart rate sensor on the Wear OS watch.
 * Emits live BPM while it is listening; the caller keeps that to the time the app is on screen, since the sensor
 * is a real battery cost.
 */
class HeartRateSensorManager(private val context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val heartRateSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_HEART_RATE)

    private val _heartRate = MutableStateFlow<Int?>(null)
    val heartRate: StateFlow<Int?> = _heartRate.asStateFlow()

    val isSensorAvailable: Boolean
        get() = heartRateSensor != null

    /** Either one is enough; which one the watch accepts depends on its Wear OS version (see [PERMISSIONS]). */
    val hasPermission: Boolean
        get() = PERMISSIONS.any {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }

    private var listening = false

    /** Safe to call again; does nothing without the permission or a sensor, or when already listening. */
    fun startListening() {
        if (listening || !hasPermission || heartRateSensor == null || sensorManager == null) return
        listening = sensorManager.registerListener(
            this,
            heartRateSensor,
            SensorManager.SENSOR_DELAY_NORMAL,
        )
    }

    fun stopListening() {
        if (listening) sensorManager?.unregisterListener(this)
        listening = false
        _heartRate.value = null
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_HEART_RATE) {
            val bpm = event.values.firstOrNull()?.toInt() ?: 0
            if (bpm > 30 && bpm < 240) {
                _heartRate.value = bpm
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op
    }

    companion object {
        /**
         * Older Wear OS gates the heart-rate sensor behind BODY_SENSORS. Newer versions (seen on the Wear OS 7
         * emulator, which lists READ_HEART_RATE as the sensor's permission) use the granular health permission
         * and just refuse BODY_SENSORS. Ask for both in one prompt; each version only understands one of them.
         */
        val PERMISSIONS = arrayOf(
            android.Manifest.permission.BODY_SENSORS,
            "android.permission.health.READ_HEART_RATE",
        )
    }
}
