package com.naryzach.ironlog.wear.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.naryzach.ironlog.wear.ui.theme.IronLogWearTheme

@Composable
fun WearFocusApp(
    viewModel: WearFocusViewModel = viewModel(),
) {
    val state by viewModel.workoutState.collectAsState()
    val remainingSec by viewModel.localRemainingSeconds.collectAsState()
    val timerSec by viewModel.localTimerSeconds.collectAsState()
    val heartRate by viewModel.heartRateManager.heartRate.collectAsState()

    IronLogWearTheme {
        when {
            !state.hasActiveWorkout || state.isAllDone -> {
                WearIdleScreen(
                    isAllDone = state.isAllDone,
                    workoutName = state.workoutName,
                    heartRate = heartRate,
                    onAddSet = { viewModel.addSet() },
                    onFinishWorkout = { viewModel.finishWorkout() },
                )
            }
            state.isResting -> {
                WearRestScreen(
                    state = state,
                    remainingSeconds = remainingSec,
                    heartRate = heartRate,
                    onAdjustRest = { viewModel.adjustRest(it) },
                    onSkipRest = { viewModel.skipRest() },
                )
            }
            else -> {
                WearFocusScreen(
                    state = state,
                    heartRate = heartRate,
                    onAdjustWeight = { viewModel.adjustWeight(it) },
                    onAdjustReps = { viewModel.adjustReps(it) },
                    onCycleSetType = { viewModel.cycleSetType() },
                    onAddSet = { viewModel.addSet() },
                    onCompleteSet = { viewModel.completeSet() },
                    timerSeconds = timerSec,
                    onStartTimer = { viewModel.startTimer() },
                    onStopTimer = { viewModel.stopTimer() },
                )
            }
        }
    }
}
