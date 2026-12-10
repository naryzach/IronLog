package com.naryzach.ironlog.wear.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import androidx.wear.compose.material.CompactChip
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import com.naryzach.ironlog.wear.ui.theme.WearPrimary
import com.naryzach.ironlog.wear.ui.theme.WearSuccess

@Composable
fun WearIdleScreen(
    isAllDone: Boolean,
    workoutName: String,
    heartRate: Int?,
    onAddSet: () -> Unit,
    onFinishWorkout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // starts at the top for the same reason as WearFocusScreen: centering on the button pushes the tick under the clock
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    Scaffold(
        timeText = { TimeText() },
        positionIndicator = if (isAllDone) ({ PositionIndicator(scalingLazyListState = listState) }) else null,
        modifier = modifier.fillMaxSize(),
    ) {
        if (isAllDone) {
            ScalingLazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                autoCentering = null,
                contentPadding = PaddingValues(top = 8.dp, bottom = 30.dp),
            ) {
                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(top = 18.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Workout Complete",
                            tint = WearSuccess,
                            modifier = Modifier.size(34.dp),
                        )
                        if (workoutName.isNotBlank()) {
                            Text(
                                text = workoutName,
                                style = MaterialTheme.typography.caption2,
                                color = MaterialTheme.colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        Text(
                            text = "All sets done!",
                            style = MaterialTheme.typography.title3,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
                item {
                    Button(
                        onClick = onFinishWorkout,
                        colors = ButtonDefaults.buttonColors(
                            backgroundColor = WearSuccess,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier
                            .fillMaxWidth(0.90f)
                            .height(46.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Finish workout", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                item {
                    CompactChip(
                        onClick = onAddSet,
                        label = { Text("+ Add another set", fontSize = 11.sp) },
                        colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF1C1D22)),
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
                if (heartRate != null && heartRate > 0) {
                    item { HeartRatePill(heartRate) }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.FitnessCenter,
                    contentDescription = "IronLog",
                    tint = WearPrimary,
                    modifier = Modifier.size(32.dp),
                )
                Text(
                    text = "IronLog",
                    style = MaterialTheme.typography.title3,
                    fontWeight = FontWeight.Bold,
                    color = WearPrimary,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Text(
                    text = "No active workout",
                    style = MaterialTheme.typography.caption1,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Text(
                    text = "Start a workout on your phone to track sets from your watch.",
                    style = MaterialTheme.typography.caption2,
                    color = MaterialTheme.colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 2.dp, start = 8.dp, end = 8.dp),
                )

                if (heartRate != null && heartRate > 0) {
                    Spacer(Modifier.height(8.dp))
                    HeartRatePill(heartRate)
                }
            }
        }
    }
}

@Composable
private fun HeartRatePill(heartRate: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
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
