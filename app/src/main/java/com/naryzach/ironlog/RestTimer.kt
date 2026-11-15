package com.naryzach.ironlog

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.ceil

/** [endsAtWall] is when the rest finishes on the wall clock, so the notification can count down on its own. */
data class RestState(val remainingSeconds: Int, val totalSeconds: Int, val endsAtWall: Long = 0L)

/** App-wide rest countdown so it keeps running while you navigate between screens. */
class RestTimer(private val context: Context, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow<RestState?>(null)
    val state: StateFlow<RestState?> = _state.asStateFlow()

    private var endsAt = 0L
    private var endsAtWall = 0L
    private var total = 0
    private var job: Job? = null

    fun start(seconds: Int) {
        total = seconds.coerceIn(5, 3600)
        endsAt = SystemClock.elapsedRealtime() + total * 1000L
        endsAtWall = System.currentTimeMillis() + total * 1000L
        run()
    }

    fun adjust(deltaSeconds: Int) {
        if (_state.value == null) return
        endsAt += deltaSeconds * 1000L
        endsAtWall += deltaSeconds * 1000L
        total = (total + deltaSeconds).coerceAtLeast(5)
        if (endsAt <= SystemClock.elapsedRealtime()) finish() else run()
    }

    fun stop() {
        job?.cancel()
        _state.value = null
    }

    private fun run() {
        job?.cancel()
        job = scope.launch {
            while (isActive) {
                val now = SystemClock.elapsedRealtime()
                val remMs = endsAt - now
                if (remMs <= 0L) {
                    finish()
                    break
                }
                val remainingSec = ceil(remMs / 1000.0).toInt().coerceAtLeast(0)
                _state.value = RestState(remainingSec, total, endsAtWall)

                // Sleep until the exact millisecond when the next whole second ticks down.
                // Add 10ms buffer to guarantee elapsedRealtime has crossed into the next second.
                val msUntilNextSecond = ((remMs - 1L) % 1000L) + 1L
                delay((msUntilNextSecond + 10L).coerceIn(20L, 1010L))
            }
        }
    }

    private fun finish() {
        job?.cancel()
        _state.value = null
        vibrate()
    }

    private fun vibrate() {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31)
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        else @Suppress("DEPRECATION") (context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)
        vibrator?.takeIf { it.hasVibrator() }?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 250, 120, 250, 120, 400), -1))
    }
}
