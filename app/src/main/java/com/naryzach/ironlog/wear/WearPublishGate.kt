package com.naryzach.ironlog.wear

import com.naryzach.ironlog.wear.protocol.WearWorkoutState

/**
 * Decides whether a snapshot is worth sending to the watch: only when something the watch shows has changed since the
 * last one that went out. The timestamp changes on every build and the watch counts the rest down itself from
 * `restEndsAtWall`, so neither of those counts. A running stopwatch's start time is worked out afresh each build and
 * differs by a few milliseconds, so it only counts to the second.
 */
internal class WearPublishGate {
    private var lastSent: WearWorkoutState? = null

    fun hasChanged(state: WearWorkoutState): Boolean = comparable(state) != lastSent

    fun sent(state: WearWorkoutState) {
        lastSent = comparable(state)
    }

    private fun comparable(state: WearWorkoutState) =
        state.copy(timestamp = 0L, restRemainingSec = 0, timerStartedAtWall = state.timerStartedAtWall / 1000L)

    companion object {
        /** How long to leave the watch alone after a failed send (no watch paired, Play services busy). */
        const val RETRY_AFTER_MS = 30_000L
    }
}
