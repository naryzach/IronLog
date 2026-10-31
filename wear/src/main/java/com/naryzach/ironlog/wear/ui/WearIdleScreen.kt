package com.naryzach.ironlog.wear.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import com.naryzach.ironlog.wear.ui.theme.WearPrimary
import com.naryzach.ironlog.wear.ui.theme.WearSuccess

@Composable
fun WearIdleScreen(
    isAllDone: Boolean,
    heartRate: Int?,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        timeText = { TimeText() },
        modifier = modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (isAllDone) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Workout Complete",
                    tint = WearSuccess,
                    modifier = Modifier.size(36.dp),
                )
                Text(
                    text = "All sets done!",
                    style = MaterialTheme.typography.title3,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    text = "Finish your workout on your phone.",
                    style = MaterialTheme.typography.caption2,
                    color = MaterialTheme.colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 2.dp),
                )
            } else {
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
            }

            if (heartRate != null && heartRate > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(top = 8.dp)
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
        }
    }
}
