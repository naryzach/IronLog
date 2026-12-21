package com.naryzach.ironlog

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Plays [pattern] (off/on/off/on... in milliseconds) once, if the device has a vibrator. */
internal fun Context.vibratePattern(pattern: LongArray) {
    val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31)
        (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    else @Suppress("DEPRECATION") (getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)
    vibrator?.takeIf { it.hasVibrator() }?.vibrate(VibrationEffect.createWaveform(pattern, -1))
}
