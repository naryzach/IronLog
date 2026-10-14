package com.naryzach.ironlog.ui.stats

import com.naryzach.ironlog.ui.exercises.ExerciseTitleBlock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import com.naryzach.ironlog.ui.components.TimeframeBar
import com.naryzach.ironlog.ui.components.rememberTimeframe
import java.time.LocalDate
import java.time.ZoneId
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naryzach.ironlog.data.TrackType
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.formatWeight
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.domain.Analytics
import com.naryzach.ironlog.domain.SessionPoint
import com.naryzach.ironlog.ui.components.AppCard
import com.naryzach.ironlog.ui.components.CenteredProgress
import com.naryzach.ironlog.ui.components.ChartPoint
import com.naryzach.ironlog.ui.components.EmptyState
import com.naryzach.ironlog.ui.components.Fmt
import com.naryzach.ironlog.ui.components.LineChart
import com.naryzach.ironlog.ui.components.SectionTitle
import com.naryzach.ironlog.ui.components.StatTile
import com.naryzach.ironlog.ui.components.container

private enum class Metric(val label: String) { E1RM("Est. 1RM"), TOP("Top weight"), VOLUME("Volume"), REPS("Total reps"), TIME("Time") }

/** Everything you've done on one exercise: records, progress chart, rep records and past sessions. */
@Composable
fun ExerciseHistoryList(
    ex: ExerciseEntity,
    modifier: Modifier = Modifier,
    bottomPadding: androidx.compose.ui.unit.Dp = 24.dp,
    /** Opens the detailed list of sessions (workout, date, every set with its estimated 1RM). */
    onOpenSessions: (() -> Unit)? = null,
) {
    val c = container()
    val records by c.workouts.setRecords.collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by c.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    // the timeframe narrows everything on this tab (tiles, chart, rep records, sessions); it is remembered per exercise
    val (timeframe, setTimeframe) = rememberTimeframe("exercise-${ex.id}")
    val zone = remember { ZoneId.systemDefault() }
    val ever = remember(records, ex.id) { Analytics.exerciseStats(records, ex.id) }
    val stats = remember(records, ex.id, timeframe) {
        val today = LocalDate.now(zone)
        Analytics.exerciseStats(records.filter { it.exerciseId == ex.id && timeframe.contains(Analytics.toDate(it.date, zone), today) }, ex.id)
    }
    val timed = ex.trackType == TrackType.DURATION
    val metrics = if (timed) listOf(Metric.TIME) else listOf(Metric.E1RM, Metric.TOP, Metric.VOLUME, Metric.REPS)
    var metric by rememberSaveable(ex.id) { mutableStateOf(metrics.first()) }
    val unit = settings.unit

    if (ever.sessions.isEmpty()) {
        EmptyState(Icons.AutoMirrored.Filled.ShowChart, "No history yet", "Log this exercise in a workout and your progress shows up here.", modifier)
        return
    }

    fun value(s: SessionPoint): Double? = when (metric) {
        Metric.E1RM -> s.bestE1rmKg?.let { unit.fromKg(it) }
        Metric.TOP -> unit.fromKg(s.topWeightKg).takeIf { it > 0 }
        Metric.VOLUME -> unit.fromKg(s.volumeKg).takeIf { it > 0 }
        Metric.REPS -> s.totalReps.toDouble().takeIf { it > 0 }
        Metric.TIME -> s.totalSeconds.toDouble().takeIf { it > 0 }
    }
    // derived numbers (est. 1RM, unit conversions) are shown to one decimal
    val points = stats.sessions.takeLast(40).mapNotNull { s -> value(s)?.let { ChartPoint(Fmt.shortDayYear(s.date), Math.round(it * 10) / 10.0) } }
    val suffix = when (metric) { Metric.REPS -> ""; Metric.TIME -> "s"; else -> " ${unit.label}" }

    Column(modifier) {
    TimeframeBar(timeframe, setTimeframe, Modifier.padding(top = 8.dp))
    if (stats.sessions.isEmpty()) {
        EmptyState(Icons.AutoMirrored.Filled.ShowChart, "Nothing in this range", "Pick a longer timeframe, or All time, to see your sessions.")
    } else LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (timed) {
                    StatTile("Longest hold", "${stats.longestHoldSeconds}s", Modifier.weight(1f))
                    StatTile("Sessions", "${stats.sessions.size}", Modifier.weight(1f), "see all", onOpenSessions)
                } else {
                    StatTile("Heaviest", Fmt.weight(stats.heaviestKg, unit), Modifier.weight(1f))
                    StatTile("Est. 1RM", stats.bestE1rmKg?.let { Fmt.weightRounded(it, unit) } ?: "-", Modifier.weight(1f))
                }
            }
            if (!timed) Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Best session volume", Fmt.volume(stats.bestSessionVolumeKg, unit), Modifier.weight(1f))
                StatTile("Sessions", "${stats.sessions.size}", Modifier.weight(1f), "${stats.totalSets} sets · see all", onOpenSessions)
            }
        }
        item {
            SectionTitle("Progress")
            if (metrics.size > 1) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                metrics.forEach { m -> FilterChip(selected = metric == m, onClick = { metric = m }, label = { Text(m.label, maxLines = 1, softWrap = false) }) }
            }
            AppCard(
                shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) { Box(Modifier.padding(12.dp)) { LineChart(points, unit = suffix) } }
            if (metric == Metric.E1RM) Text(
                "Estimated with the Epley formula from sets of 15 reps or fewer.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (stats.repRecords.isNotEmpty()) item {
            SectionTitle("Rep records")
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text("Reps", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Best weight", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("When", Modifier.weight(1.3f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
            }
            HorizontalDivider()
            stats.repRecords.take(15).forEach { r ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text("${r.reps}", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text(Fmt.weight(r.weightKg, unit), Modifier.weight(1f))
                    Text(Fmt.shortDayYear(r.date), Modifier.weight(1.3f), textAlign = TextAlign.End, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Sessions", Modifier.weight(1f))
                if (onOpenSessions != null) TextButton(onOpenSessions) { Text("See every set") }
            }
            stats.sessions.asReversed().take(30).forEach { s ->
                Row(
                    Modifier.fillMaxWidth().then(if (onOpenSessions != null) Modifier.clickable(onClick = onOpenSessions) else Modifier).padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(Fmt.shortDayYear(s.date), Modifier.weight(0.42f), fontWeight = FontWeight.Medium, maxLines = 1)
                    Text(
                        if (timed) "${s.totalSeconds}s over ${s.sets} sets"
                        else "${s.sets} sets · top ${formatWeight(unit.fromKg(s.topWeightKg))} ${unit.label}",
                        Modifier.weight(0.58f), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, maxLines = 1,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
        }
    }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseStatsScreen(exerciseId: String, onBack: () -> Unit, onOpenSessions: (() -> Unit)? = null) {
    val exercise by container().exercises.observe(exerciseId).collectAsStateWithLifecycle(initialValue = null)
    val ex = exercise
    if (ex == null) { CenteredProgress(); return }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { ExerciseTitleBlock(ex) },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding -> ExerciseHistoryList(ex, Modifier.padding(padding), onOpenSessions = onOpenSessions) }
}
