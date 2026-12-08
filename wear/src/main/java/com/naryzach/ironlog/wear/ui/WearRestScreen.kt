package com.naryzach.ironlog.wear.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Favorite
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
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.CompactButton
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import com.naryzach.ironlog.wear.protocol.WearWorkoutState
import com.naryzach.ironlog.wear.ui.theme.WearPrimary
import java.util.Locale

@Composable
fun WearRestScreen(
    state: WearWorkoutState,
    remainingSeconds: Int,
    heartRate: Int?,
    onAdjustRest: (Int) -> Unit,
    onSkipRest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val total = state.restTotalSec.coerceAtLeast(1)
    val progress = (remainingSeconds.toFloat() / total).coerceIn(0f, 1f)

    val m = remainingSeconds / 60
    val s = remainingSeconds % 60
    val timeFormatted = String.format(Locale.US, "%d:%02d", m, s)

    // No clock here: the progress ring hugs the bezel exactly where TimeText is drawn, so they overlapped
    Scaffold(
        modifier = modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier.fillMaxSize().padding(6.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Bezel Circular Progress Indicator
            CircularProgressIndicator(
                progress = progress,
                modifier = Modifier.fillMaxSize(),
                strokeWidth = 5.dp,
                indicatorColor = WearPrimary,
                trackColor = Color(0xFF22242B),
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize(0.85f),
            ) {
                Text(
                    text = "REST",
                    style = MaterialTheme.typography.caption2,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colors.onSurfaceVariant,
                    letterSpacing = 1.sp,
                )

                // Large digital countdown
                Text(
                    text = timeFormatted,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(vertical = 1.dp),
                )

                // Live Heart Rate if available
                if (heartRate != null && heartRate > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF261214))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = "Heart Rate",
                            tint = Color(0xFFE5484D),
                            modifier = Modifier.size(10.dp),
                        )
                        Spacer(Modifier.size(3.dp))
                        Text(
                            text = "$heartRate bpm",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFF8B8E),
                        )
                    }
                }

                // Up next preview summary
                state.upNextSummary?.let { summary ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(top = 2.dp, bottom = 4.dp, start = 18.dp, end = 18.dp),
                    ) {
                        upNextLines(summary).forEach { line ->
                            Text(
                                text = line,
                                fontSize = 11.sp,
                                color = MaterialTheme.colors.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Action controls: -15s, Skip, +15s
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    CompactButton(
                        onClick = { onAdjustRest(-15) },
                        colors = ButtonDefaults.secondaryButtonColors(
                            backgroundColor = Color(0xFF242630),
                        ),
                        modifier = Modifier.size(32.dp),
                    ) {
                        Text("-15", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = onSkipRest,
                        colors = ButtonDefaults.buttonColors(
                            backgroundColor = WearPrimary,
                            contentColor = Color.Black,
                        ),
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FastForward,
                            contentDescription = "Skip rest",
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    CompactButton(
                        onClick = { onAdjustRest(15) },
                        colors = ButtonDefaults.secondaryButtonColors(
                            backgroundColor = Color(0xFF242630),
                        ),
                        modifier = Modifier.size(32.dp),
                    ) {
                        Text("+15", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * The phone sends "Set 4 of 4 · Bench Press · 185 lb × 6". The name goes on its own line, the set and its numbers
 * on the next, so neither breaks in the middle on a round screen.
 */
internal fun upNextLines(summary: String): List<String> {
    val parts = summary.split(" · ")
    if (parts.size < 3) return listOf(summary)
    return listOf(parts.subList(1, parts.size - 1).joinToString(" · "), "${parts.first()} · ${parts.last()}")
}
