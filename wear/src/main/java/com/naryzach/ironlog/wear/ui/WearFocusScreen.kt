package com.naryzach.ironlog.wear.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CompactButton
import androidx.wear.compose.material.CompactChip
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import com.naryzach.ironlog.wear.protocol.WearWorkoutState
import com.naryzach.ironlog.wear.ui.theme.WearPrimary
import com.naryzach.ironlog.wear.ui.theme.WearSuccess

@Composable
fun WearFocusScreen(
    state: WearWorkoutState,
    heartRate: Int?,
    onAdjustWeight: (Double) -> Unit,
    onAdjustReps: (Int) -> Unit,
    onCycleSetType: () -> Unit,
    onAddSet: () -> Unit,
    onCompleteSet: () -> Unit,
    /** Whole seconds on the stopwatch of a timed set (0 when none is running). */
    timerSeconds: Int = 0,
    onStartTimer: () -> Unit = {},
    onStopTimer: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    // Open at the top: centering on a later item pushes a tall header (superset, two-line name) under the clock.
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)

    // + and - go by the first size (the phone's setting); tapping the small label moves to the next, finer one
    val weightSteps = weightStepsOf(state)
    val secondSteps = secondStepsOf(state)
    var weightStepIx by remember(state.exerciseId) { mutableIntStateOf(0) }
    var secondStepIx by remember(state.exerciseId) { mutableIntStateOf(0) }
    val weightStep = weightSteps[weightStepIx % weightSteps.size]
    val secondStep = secondSteps[secondStepIx % secondSteps.size]

    Scaffold(
        timeText = { TimeText() },
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) },
        modifier = modifier.fillMaxSize(),
    ) {
        ScalingLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            autoCentering = null,
            contentPadding = PaddingValues(top = 21.dp, bottom = 40.dp),
        ) {
            // Exercise Title & Equipment Header
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (!state.supersetLabel.isNullOrBlank()) {
                        Text(
                            text = state.supersetLabel.uppercase(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = WearPrimary,
                            letterSpacing = 0.6.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Text(
                        text = state.exerciseName,
                        style = MaterialTheme.typography.title3,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = WearPrimary,
                    )
                    if (state.equipmentLabel.isNotBlank()) {
                        Text(
                            text = state.equipmentLabel,
                            style = MaterialTheme.typography.caption2,
                            color = MaterialTheme.colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    val label = state.setLabel.ifBlank {
                        when (state.setType) {
                            "warmup" -> "Warm-up set"
                            "drop" -> "Drop set"
                            "failure" -> "To failure"
                            else -> "Set ${state.setIndex + 1} of ${state.totalSets}"
                        }
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.caption1,
                        fontWeight = FontWeight.SemiBold,
                        color = when (state.setType) {
                            "warmup" -> Color(0xFFFFB74D)
                            "drop" -> Color(0xFF64B5F6)
                            "failure" -> Color(0xFFE57373)
                            else -> MaterialTheme.colors.onSurface
                        },
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    if (state.previousSummary != null) {
                        Text(
                            text = state.previousSummary,
                            style = MaterialTheme.typography.caption2,
                            color = MaterialTheme.colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 1.dp),
                        )
                    }
                }
            }

            // Live Heart Rate Pill if available
            if (heartRate != null && heartRate > 0) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF261214))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = "Heart Rate",
                            tint = Color(0xFFE5484D),
                            modifier = Modifier.size(12.dp),
                        )
                        Spacer(Modifier.size(4.dp))
                        Text(
                            text = "$heartRate bpm",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFF8B8E),
                        )
                    }
                }
            }

            // Weight Stepper (if weight exercise)
            if (state.trackType != "duration") {
                item {
                    WearStepper(
                        label = state.unitLabel,
                        value = state.weightDisplay,
                        suggested = state.isWeightSuggested,
                        onMinus = { onAdjustWeight(-weightStep) },
                        onPlus = { onAdjustWeight(weightStep) },
                        stepLabel = if (weightSteps.size > 1) "±${stepText(weightStep)}" else null,
                        onStepClick = { weightStepIx = nextStepIndex(weightStepIx, weightSteps.size) },
                    )
                }
            }

            // Reps or Duration Stepper
            item {
                val isDuration = state.trackType == "duration"
                // while a stopwatch counts, the number is its count and + / - are off
                val timing = isDuration && state.timerRunning
                WearStepper(
                    label = when {
                        timing && state.timerTargetSec > 0 -> "aim ${state.timerTargetSec}"
                        isDuration -> "seconds"
                        else -> "reps"
                    },
                    value = when {
                        timing -> "$timerSeconds"
                        isDuration -> "${state.durationSec}"
                        else -> "${state.reps}"
                    },
                    suggested = state.isRepsSuggested && !timing,
                    enabled = !timing,
                    onMinus = { onAdjustReps(if (isDuration) -secondStep else -1) },
                    onPlus = { onAdjustReps(if (isDuration) secondStep else 1) },
                    stepLabel = if (isDuration && !timing && secondSteps.size > 1) "±$secondStep" else null,
                    onStepClick = { secondStepIx = nextStepIndex(secondStepIx, secondSteps.size) },
                    highlight = timing,
                )
            }

            // A timed set can be timed from the wrist: the count takes the number's place until it is stopped
            if (state.trackType == "duration") {
                item {
                    CompactChip(
                        onClick = if (state.timerRunning) onStopTimer else onStartTimer,
                        label = { Text(if (state.timerRunning) "Stop" else "Time it", fontSize = 12.sp, maxLines = 1) },
                        icon = {
                            Icon(
                                if (state.timerRunning) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = null, modifier = Modifier.size(16.dp),
                            )
                        },
                        colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF1C1D22)),
                    )
                }
            }

            // Done / Complete Set Button
            item {
                Button(
                    onClick = onCompleteSet,
                    colors = ButtonDefaults.buttonColors(
                        backgroundColor = WearSuccess,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .fillMaxWidth(0.88f)
                        .height(48.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Done",
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(
                            text = "Done",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Secondary actions: cycle set type & add extra set
            item {
                val typeLabel = when (state.setType) {
                    "warmup" -> "Warm-up"
                    "drop" -> "Drop set"
                    "failure" -> "Failure"
                    else -> "Normal"
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
                ) {
                    // below Done, so a long note never pushes the steppers off the screen
                    if (state.notes.isNotBlank()) {
                        Text(
                            text = state.notes,
                            style = MaterialTheme.typography.caption2,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = 4.dp, start = 12.dp, end = 12.dp),
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CompactChip(
                            onClick = onCycleSetType,
                            label = { Text("Type: $typeLabel", fontSize = 11.sp, maxLines = 1) },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF1C1D22)),
                        )
                        CompactChip(
                            onClick = onAddSet,
                            label = { Text("+ Set", fontSize = 11.sp, maxLines = 1) },
                            colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF1C1D22)),
                        )
                    }
                    if (state.workoutTotalSets > 0) {
                        Text(
                            text = "${state.completedSets}/${state.workoutTotalSets} sets done",
                            style = MaterialTheme.typography.caption2,
                            color = MaterialTheme.colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WearStepper(
    label: String,
    value: String,
    suggested: Boolean,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
    /** False greys out the buttons (the number is being counted by a stopwatch). */
    enabled: Boolean = true,
    /** What one tap changes the number by ("±5"); tapping it moves to the next, finer size. Null shows nothing. */
    stepLabel: String? = null,
    onStepClick: () -> Unit = {},
    /** Draws the number in the accent colour (a stopwatch counting). */
    highlight: Boolean = false,
) {
    Row(
        modifier = modifier
            .fillMaxWidth(0.92f)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1C1D22))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        CompactButton(
            onClick = onMinus,
            enabled = enabled,
            colors = ButtonDefaults.secondaryButtonColors(
                backgroundColor = Color(0xFF2C2D35),
            ),
            modifier = Modifier.size(34.dp),
        ) {
            Icon(Icons.Filled.Remove, contentDescription = "Decrease", modifier = Modifier.size(16.dp))
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = value,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = when {
                    highlight -> WearPrimary
                    suggested -> MaterialTheme.colors.onSurface.copy(alpha = 0.5f)
                    else -> MaterialTheme.colors.onSurface
                },
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = label,
                    fontSize = 10.sp,
                    color = MaterialTheme.colors.onSurfaceVariant,
                )
                if (stepLabel != null) {
                    Text(
                        text = stepLabel,
                        fontSize = 10.sp,
                        color = MaterialTheme.colors.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .border(1.dp, Color(0xFF3A3B44), RoundedCornerShape(50))
                            .clickable(onClick = onStepClick)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }

        CompactButton(
            onClick = onPlus,
            enabled = enabled,
            colors = ButtonDefaults.secondaryButtonColors(
                backgroundColor = Color(0xFF2C2D35),
            ),
            modifier = Modifier.size(34.dp),
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Increase", modifier = Modifier.size(16.dp))
        }
    }
}
