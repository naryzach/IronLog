package com.naryzach.ironlog

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * A stopwatch running for one timed set. [startedAt] is on the [SystemClock.elapsedRealtime] clock, so the time keeps
 * counting with the screen off and across screens. [targetSec] is the time to beat (last time's), or 0 for none.
 */
data class StopwatchState(
    val workoutId: String,
    val setId: String,
    val startedAt: Long,
    val targetSec: Int = 0,
    /** Set once it is stopped but the time is still being saved: the count stays at this until the set shows it. */
    val frozenSec: Int? = null,
)

/** The arithmetic of the stopwatch, kept apart from the clock so it can be tested. */
object StopwatchMath {
    /** The seconds box takes four digits. */
    const val MAX_SECONDS = 9999

    /** Whole seconds between [startedAt] and [now]; never negative, never past what the seconds box can hold. */
    fun elapsedSeconds(startedAt: Long, now: Long): Int =
        ((now - startedAt).coerceAtLeast(0L) / 1000L).coerceAtMost(MAX_SECONDS.toLong()).toInt()

    /** How long after [startedAt] the target is reached, or null when there is none. */
    fun targetAfterMs(targetSec: Int): Long? = targetSec.takeIf { it > 0 }?.let { it * 1000L }

    /** When a stopwatch started, on the wall clock (for the watch, which has no access to this phone's elapsedRealtime). */
    fun wallStart(startedAt: Long, elapsedNow: Long, wallNow: Long): Long = wallNow - (elapsedNow - startedAt).coerceAtLeast(0L)

    /** Milliseconds until the next whole second ticks over on the display (a small buffer so the clock is past it). */
    fun msToNextTick(startedAt: Long, now: Long): Long = 1000L - ((now - startedAt).coerceAtLeast(0L) % 1000L) + 5L
}

/**
 * App-wide stopwatch for timed sets (planks, holds, carries), so it keeps running while you move between screens.
 * One at a time. Nothing is saved until it is stopped, and stopping is the caller's job: it gets the seconds back.
 */
class SetStopwatch(private val context: Context, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow<StopwatchState?>(null)
    val state: StateFlow<StopwatchState?> = _state.asStateFlow()

    private var buzz: Job? = null

    fun start(workoutId: String, setId: String, targetSec: Int) {
        stop()
        val startedAt = SystemClock.elapsedRealtime()
        _state.value = StopwatchState(workoutId, setId, startedAt, targetSec.coerceAtLeast(0))
        // a short double tick when the time to beat is reached; the clock keeps going
        StopwatchMath.targetAfterMs(targetSec)?.let { ms ->
            buzz = scope.launch {
                delay(ms)
                context.vibratePattern(longArrayOf(0, 90, 110, 90))
            }
        }
    }

    /**
     * Stops the count where it is and returns the whole seconds it counted (0 if none was running), but keeps showing
     * it, so the box doesn't flash its old value while the time is saved. Follow with [stop] once it is saved.
     */
    fun freeze(): Int {
        val running = _state.value ?: return 0
        running.frozenSec?.let { return it }
        buzz?.cancel()
        buzz = null
        val seconds = StopwatchMath.elapsedSeconds(running.startedAt, SystemClock.elapsedRealtime())
        _state.value = running.copy(frozenSec = seconds)
        return seconds
    }

    /** Stops the stopwatch and returns the whole seconds it counted (0 if none was running). */
    fun stop(): Int {
        val running = _state.value ?: return 0
        buzz?.cancel()
        buzz = null
        _state.value = null
        return running.frozenSec ?: StopwatchMath.elapsedSeconds(running.startedAt, SystemClock.elapsedRealtime())
    }
}
