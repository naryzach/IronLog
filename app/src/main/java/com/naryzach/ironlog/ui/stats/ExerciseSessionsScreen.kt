package com.naryzach.ironlog.ui.stats

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.TrackType
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.formatDuration
import com.naryzach.ironlog.data.formatWeight
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.domain.ExerciseSession
import com.naryzach.ironlog.domain.ExerciseSessions
import com.naryzach.ironlog.ui.components.AppCard
import com.naryzach.ironlog.ui.components.CenteredProgress
import com.naryzach.ironlog.ui.components.EmptyState
import com.naryzach.ironlog.ui.components.Fmt
import com.naryzach.ironlog.ui.components.TimeframeBar
import com.naryzach.ironlog.ui.components.container
import com.naryzach.ironlog.ui.components.rememberTimeframe
import com.naryzach.ironlog.ui.exercises.ExerciseTitleBlock
import java.time.LocalDate

/**
 * Every time you did one exercise, newest first: the workout it was part of, the date, and each set with its
 * estimated one-rep max. The timeframe chips narrow it to a stretch of time.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseSessionsScreen(exerciseId: String, onBack: () -> Unit, onOpenWorkout: (String) -> Unit) {
    val c = container()
    val exercise by c.exercises.observe(exerciseId).collectAsStateWithLifecycle(initialValue = null)
    val workouts by c.workouts.finishedWorkouts.collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by c.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val (timeframe, setTimeframe) = rememberTimeframe("exercise-$exerciseId", unified = settings.unifiedExerciseTimeframe)
    val ex = exercise
    if (ex == null) { CenteredProgress(); return }

    val sessions = remember(workouts, exerciseId, timeframe, settings.oneRmFormula) {
        ExerciseSessions.of(workouts, exerciseId, timeframe, LocalDate.now(), formula = settings.oneRmFormula)
    }
    val unit = settings.unit
    val timed = ex.trackType == TrackType.DURATION

    Scaffold(
        topBar = {
            TopAppBar(
                title = { ExerciseTitleBlock(ex) },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            TimeframeBar(timeframe, setTimeframe, Modifier.padding(top = 4.dp))
            val best = sessions.mapNotNull { it.bestE1rmKg }.maxOrNull()
            Text(
                buildString {
                    append(Fmt.count(sessions.size, "session"))
                    if (!timed && best != null) append(" · best est. 1RM ").append(Fmt.weightRounded(best, unit))
                },
                Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (sessions.isEmpty()) {
                EmptyState(Icons.Filled.History, "No sessions", if (timeframe.isAll) "Log this exercise in a workout and it shows up here." else "Nothing logged in this range.")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(sessions, key = { it.workoutId }) { s -> SessionCard(s, ex, unit) { onOpenWorkout(s.workoutId) } }
                }
            }
        }
    }
}

@Composable
private fun SessionCard(s: ExerciseSession, ex: ExerciseEntity, unit: WeightUnit, onOpenWorkout: () -> Unit) {
    val timed = ex.trackType == TrackType.DURATION
    val bodyweight = ex.trackType == TrackType.BODYWEIGHT_REPS
    val faint = MaterialTheme.colorScheme.onSurfaceVariant
    AppCard(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth().clickable(onClick = onOpenWorkout), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(s.workoutName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(Fmt.relativeDayYear(s.startedAt), style = MaterialTheme.typography.labelMedium, color = faint)
                }
                Text(Fmt.time(s.startedAt), style = MaterialTheme.typography.labelMedium, color = faint)
            }

            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Text("SET", Modifier.width(36.dp), style = MaterialTheme.typography.labelSmall, color = faint, textAlign = TextAlign.Center)
                Text(
                    if (timed) "TIME" else if (bodyweight) "ADDED × REPS" else "WEIGHT × REPS", Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall, color = faint,
                )
                if (!timed) Text("EST. 1RM", style = MaterialTheme.typography.labelSmall, color = faint, textAlign = TextAlign.End)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            var working = 0
            s.sets.forEach { row ->
                val set = row.set
                if (set.type != SetType.WARMUP) working++
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (set.type == SetType.NORMAL) "$working" else set.type.short, Modifier.width(36.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold,
                        color = if (set.type == SetType.NORMAL) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.tertiary,
                    )
                    Text(
                        when {
                            timed -> formatDuration(set.durationSec.toLong())
                            set.weightKg > 0 -> "${formatWeight(unit.fromKg(set.weightKg))} ${unit.label} × ${set.reps}"
                            else -> "BW × ${set.reps}"
                        } + (set.rpe?.let { "  @${formatWeight(it)}" } ?: ""),
                        Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
                    )
                    if (!timed) Text(
                        row.e1rmKg?.let { Fmt.weightRounded(it, unit) } ?: "-",
                        style = MaterialTheme.typography.bodyMedium, color = faint, textAlign = TextAlign.End,
                    )
                }
            }
            if (!timed) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Text(
                    "Volume ${Fmt.volume(s.volumeKg, unit)}" + (s.bestE1rmKg?.let { " · best est. 1RM ${Fmt.weightRounded(it, unit)}" } ?: ""),
                    Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelMedium, color = faint,
                )
            }
            if (s.note.isNotBlank()) Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.AutoMirrored.Filled.Notes, "Note", Modifier.width(16.dp), tint = faint)
                Text(s.note, style = MaterialTheme.typography.bodySmall, color = faint)
            }
        }
    }
}
