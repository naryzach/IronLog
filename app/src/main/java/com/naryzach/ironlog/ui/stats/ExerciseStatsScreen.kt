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
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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

private enum class Metric(val label: String, val shortLabel: String) {
    E1RM("Est. 1RM", "Est. 1RM"),
    TOP("Top weight", "Top"),
    VOLUME("Volume", "Volume"),
    REPS("Total reps", "Reps"),
    TIME("Time", "Time"),
}

/** Everything you've done on one exercise: records, progress chart, rep records and past sessions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseHistoryList(
    ex: ExerciseEntity,
    modifier: Modifier = Modifier,
    bottomPadding: androidx.compose.ui.unit.Dp = 24.dp,
    /** Opens the detailed list of sessions (workout, date, every set with its estimated 1RM). */
    onOpenSessions: (() -> Unit)? = null,
    /** Opens a specific workout by id when tapping a best stat tile, rep record, or session row. */
    onOpenWorkout: ((String) -> Unit)? = null,
) {
    val c = container()
    val records by c.workouts.setRecords.collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by c.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    // the timeframe narrows everything on this tab (tiles, chart, rep records, sessions); it is remembered per exercise
    val (timeframe, setTimeframe) = rememberTimeframe("exercise-${ex.id}", unified = settings.unifiedExerciseTimeframe)
    val zone = remember { ZoneId.systemDefault() }
    val formula = settings.oneRmFormula
    val ever = remember(records, ex.id, formula) { Analytics.exerciseStats(records, ex.id, zone, formula) }
    val stats = remember(records, ex.id, timeframe, formula) {
        val today = LocalDate.now(zone)
        Analytics.exerciseStats(
            records.filter { it.exerciseId == ex.id && timeframe.contains(Analytics.toDate(it.date, zone), today) },
            ex.id,
            zone,
            formula,
        )
    }
    val timed = ex.trackType == TrackType.DURATION
    val bodyweight = ex.trackType == TrackType.BODYWEIGHT_REPS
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
    fun detail(s: SessionPoint): String? = when (metric) {
        Metric.E1RM ->
            if (s.bestE1rmWeightKg > 0 && s.bestE1rmReps > 0) "${formatWeight(unit.fromKg(s.bestE1rmWeightKg))} ${unit.label} × ${s.bestE1rmReps}" else null
        Metric.TOP ->
            if (s.topWeightKg > 0 && s.topWeightReps > 0) "${formatWeight(unit.fromKg(s.topWeightKg))} ${unit.label} × ${s.topWeightReps}" else null
        Metric.VOLUME ->
            "${s.sets} ${if (s.sets == 1) "set" else "sets"} · ${s.totalReps} reps" +
                if (s.topWeightKg > 0 && s.topWeightReps > 0) " (top ${formatWeight(unit.fromKg(s.topWeightKg))} × ${s.topWeightReps})" else ""
        Metric.REPS ->
            "${s.sets} ${if (s.sets == 1) "set" else "sets"}" +
                if (s.topWeightKg > 0) " · top ${formatWeight(unit.fromKg(s.topWeightKg))} ${unit.label}" else ""
        Metric.TIME ->
            "${s.sets} ${if (s.sets == 1) "set" else "sets"}"
    }
    // derived numbers (est. 1RM, unit conversions) are shown to one decimal; plot all sessions in the selected timeframe
    val points = stats.sessions.mapNotNull { s ->
        value(s)?.let { ChartPoint(Fmt.shortDayYear(s.date), Math.round(it * 10) / 10.0, detail(s), date = s.date) }
    }
    val suffix = when (metric) { Metric.REPS -> ""; Metric.TIME -> "s"; else -> " ${unit.label}" }

    Column(modifier) {
    TimeframeBar(timeframe, setTimeframe, Modifier.padding(top = 8.dp))
    if (stats.sessions.isEmpty()) {
        EmptyState(Icons.AutoMirrored.Filled.ShowChart, "Nothing in this range", "Pick a longer timeframe, or All time, to see your sessions.")
    } else LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (timed) {
                    StatTile(
                        label = "Longest hold",
                        value = "${stats.longestHoldSeconds}s",
                        modifier = Modifier.weight(1f),
                        sub = stats.longestHoldDate?.let { Fmt.shortDayYear(it) },
                        onClick = stats.longestHoldWorkoutId?.takeIf { it.isNotEmpty() }?.let { id -> onOpenWorkout?.let { open -> { open(id) } } },
                    )
                    StatTile("Sessions", "${stats.sessions.size}", Modifier.weight(1f), "see all", onOpenSessions)
                } else {
                    StatTile(
                        label = "Heaviest",
                        value = if (stats.heaviestKg > 0) Fmt.weight(stats.heaviestKg, unit) else "-",
                        modifier = Modifier.weight(1f),
                        sub = if (stats.heaviestKg > 0 && stats.heaviestReps > 0) {
                            "${stats.heaviestReps} reps" + (stats.heaviestDate?.let { " · ${Fmt.shortDayYear(it)}" } ?: "")
                        } else null,
                        onClick = stats.heaviestWorkoutId?.takeIf { it.isNotEmpty() }?.let { id -> onOpenWorkout?.let { open -> { open(id) } } },
                    )
                    StatTile(
                        label = "Est. 1RM",
                        value = stats.bestE1rmKg?.let { Fmt.weightRounded(it, unit) } ?: "-",
                        modifier = Modifier.weight(1f),
                        sub = if (stats.bestE1rmWeightKg > 0 && stats.bestE1rmReps > 0) {
                            "${formatWeight(unit.fromKg(stats.bestE1rmWeightKg))} ${unit.label} × ${stats.bestE1rmReps}"
                        } else null,
                        onClick = stats.bestE1rmWorkoutId?.takeIf { it.isNotEmpty() }?.let { id -> onOpenWorkout?.let { open -> { open(id) } } },
                    )
                }
            }
            if (!timed) Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(
                    label = "Best session volume",
                    value = if (stats.bestSessionVolumeKg > 0) Fmt.volume(stats.bestSessionVolumeKg, unit) else "-",
                    modifier = Modifier.weight(1f),
                    sub = stats.bestVolumeDate?.let { Fmt.shortDayYear(it) },
                    onClick = stats.bestVolumeWorkoutId?.takeIf { it.isNotEmpty() }?.let { id -> onOpenWorkout?.let { open -> { open(id) } } },
                )
                StatTile("Sessions", "${stats.sessions.size}", Modifier.weight(1f), "${stats.totalSets} sets · see all", onOpenSessions)
            }
        }
        item {
            SectionTitle("Progress")
            if (metrics.size > 1) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    metrics.forEachIndexed { i, m ->
                        SegmentedButton(
                            selected = metric == m,
                            onClick = { metric = m },
                            shape = SegmentedButtonDefaults.itemShape(i, metrics.size),
                            icon = {},
                            label = { Text(m.shortLabel, maxLines = 1, softWrap = false) },
                        )
                    }
                }
            }
            AppCard(
                shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) { Box(Modifier.padding(12.dp)) { LineChart(points, unit = suffix) } }
            if (metric == Metric.E1RM) Text(
                "Estimated with the ${formula.label} formula from sets of 15 reps or fewer.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp),
            )
        }
        val showByWeight = !timed && (metric == Metric.REPS || (stats.repRecords.isEmpty() && stats.weightRepRecords.isNotEmpty()))
        if (showByWeight && stats.weightRepRecords.isNotEmpty()) item {
            val rows = remember(stats.weightRepRecords) {
                stats.weightRepRecords.sortedWith(compareByDescending< com.naryzach.ironlog.domain.WeightRepRecord> { it.reps }.thenByDescending { it.weightKg })
            }
            SectionTitle("Rep records")
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text("Weight", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Best reps", Modifier.weight(1.1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("When", Modifier.weight(1.2f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
            }
            HorizontalDivider()
            rows.take(15).forEach { r ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .then(
                            if (onOpenWorkout != null && r.workoutId.isNotEmpty()) Modifier.clickable { onOpenWorkout(r.workoutId) }
                            else Modifier,
                        )
                        .padding(vertical = 8.dp),
                ) {
                    Text(
                        when {
                            r.weightKg <= 0.0 -> "BW"
                            bodyweight -> "+${Fmt.weight(r.weightKg, unit)}"
                            else -> Fmt.weight(r.weightKg, unit)
                        },
                        Modifier.weight(1f),
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text("${r.reps} reps", Modifier.weight(1.1f))
                    Text(Fmt.shortDayYear(r.date), Modifier.weight(1.2f), textAlign = TextAlign.End, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        } else if (stats.repRecords.isNotEmpty()) item {
            val rows = remember(stats.repRecords, metric) {
                when (metric) {
                    Metric.E1RM -> stats.repRecords.filter { it.e1rmKg != null }
                        .sortedWith(compareByDescending<com.naryzach.ironlog.domain.RepRecord> { it.e1rmKg ?: 0.0 }.thenBy { it.reps })
                    Metric.VOLUME -> stats.repRecords
                        .sortedWith(compareByDescending<com.naryzach.ironlog.domain.RepRecord> { it.volumeKg }.thenBy { it.reps })
                    else -> stats.repRecords
                        .sortedWith(compareByDescending<com.naryzach.ironlog.domain.RepRecord> { it.weightKg }.thenBy { it.reps })
                }
            }
            val sectionTitle = when (metric) {
                Metric.E1RM -> "Est. 1RM records"
                Metric.VOLUME -> "Volume records"
                Metric.TOP -> "Top weight records"
                else -> "Rep records"
            }
            val headerLabel = when (metric) {
                Metric.E1RM -> "Best est. 1RM"
                Metric.VOLUME -> "Best volume"
                else -> "Best weight"
            }
            SectionTitle(sectionTitle)
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text("Reps", Modifier.weight(0.6f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(headerLabel, Modifier.weight(1.4f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("When", Modifier.weight(1.1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
            }
            HorizontalDivider()
            rows.take(15).forEach { r ->
                val valueText = when (metric) {
                    Metric.E1RM -> "${r.e1rmKg?.let { Fmt.weightRounded(it, unit) } ?: Fmt.weight(r.weightKg, unit)} (${formatWeight(unit.fromKg(r.weightKg))} × ${r.reps})"
                    Metric.VOLUME -> "${Fmt.volume(r.volumeKg, unit)} (${formatWeight(unit.fromKg(r.weightKg))} × ${r.reps})"
                    else -> Fmt.weight(r.weightKg, unit)
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .then(
                            if (onOpenWorkout != null && r.workoutId.isNotEmpty()) Modifier.clickable { onOpenWorkout(r.workoutId) }
                            else Modifier,
                        )
                        .padding(vertical = 8.dp),
                ) {
                    Text("${r.reps}", Modifier.weight(0.6f), fontWeight = FontWeight.SemiBold)
                    Text(valueText, Modifier.weight(1.4f))
                    Text(Fmt.shortDayYear(r.date), Modifier.weight(1.1f), textAlign = TextAlign.End, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Sessions", Modifier.weight(1f))
                if (onOpenSessions != null) TextButton(onOpenSessions) { Text("See every set") }
            }
            stats.sessions.asReversed().take(30).forEach { s ->
                val rowClick: (() -> Unit)? = when {
                    onOpenWorkout != null && s.workoutId.isNotEmpty() -> ({ onOpenWorkout(s.workoutId) })
                    onOpenSessions != null -> onOpenSessions
                    else -> null
                }
                Row(
                    Modifier.fillMaxWidth().then(if (rowClick != null) Modifier.clickable(onClick = rowClick) else Modifier).padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(Fmt.shortDayYear(s.date), Modifier.weight(0.42f), fontWeight = FontWeight.Medium, maxLines = 1)
                    Text(
                        if (timed) "${s.totalSeconds}s over ${s.sets} sets"
                        else "${s.sets} sets · top ${formatWeight(unit.fromKg(s.topWeightKg))} ${unit.label}" +
                            if (s.topWeightReps > 0) " × ${s.topWeightReps}" else "",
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
fun ExerciseStatsScreen(
    exerciseId: String,
    onBack: () -> Unit,
    onOpenAbout: (() -> Unit)? = null,
    onOpenSessions: (() -> Unit)? = null,
    onOpenWorkout: ((String) -> Unit)? = null,
) {
    val exercise by container().exercises.observe(exerciseId).collectAsStateWithLifecycle(initialValue = null)
    val ex = exercise
    if (ex == null) { CenteredProgress(); return }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { ExerciseTitleBlock(ex) },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    if (onOpenAbout != null) {
                        IconButton(onClick = onOpenAbout) {
                            Icon(Icons.Outlined.Info, contentDescription = "About exercise")
                        }
                    }
                },
            )
        },
    ) { padding -> ExerciseHistoryList(ex, Modifier.padding(padding), onOpenSessions = onOpenSessions, onOpenWorkout = onOpenWorkout) }
}
