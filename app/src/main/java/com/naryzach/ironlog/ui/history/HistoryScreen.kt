package com.naryzach.ironlog.ui.history

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewHeadline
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.db.WorkoutFull
import com.naryzach.ironlog.data.displayName
import com.naryzach.ironlog.data.equipmentLabel
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.domain.SupersetMarks
import com.naryzach.ironlog.ui.theme.supersetColor
import com.naryzach.ironlog.ui.components.AppCard
import com.naryzach.ironlog.ui.components.EmptyState
import com.naryzach.ironlog.ui.components.Fmt
import com.naryzach.ironlog.ui.components.container
import kotlinx.coroutines.launch
import java.time.ZoneId

/**
 * Every finished workout, newest first, all the way back. Each card is a full summary - how long, how many sets,
 * how much volume, and every exercise with its number of sets - or, with the toggle in the top bar, a compact card
 * that only names the first few exercises.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HistoryScreen(onOpen: (String) -> Unit) {
    val c = container()
    val workouts by c.workouts.finishedWorkouts.collectAsStateWithLifecycle(initialValue = emptyList())
    val exercises by c.exercises.exercises.collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by c.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val byId = remember(exercises) { exercises.associateBy { it.id } }
    val scope = rememberCoroutineScope()
    val zone = remember { ZoneId.systemDefault() }
    val compact = settings.historyCompact

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("History") },
                actions = {
                    IconButton({ scope.launch { c.settings.setHistoryCompact(!compact) } }) {
                        Icon(
                            if (compact) Icons.Filled.ViewAgenda else Icons.Filled.ViewHeadline,
                            if (compact) "Show full summaries" else "Show compact cards",
                        )
                    }
                    IconButton({
                        scope.launch {
                            // start the past workout yesterday evening so it doesn't collide with today's training
                            val yesterdayEvening = java.time.LocalDate.now(zone).minusDays(1).atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
                            onOpen(c.workouts.createPast(yesterdayEvening))
                        }
                    }) { Icon(Icons.Filled.Add, "Log a past workout") }
                },
            )
        },
    ) { padding ->
        if (workouts.isEmpty()) {
            EmptyState(
                Icons.Filled.History, "No workouts yet",
                "Finished workouts show up here. Tap + to log one you did earlier.",
                Modifier.padding(padding),
            )
        } else {
            val grouped = remember(workouts) { workouts.groupBy { Fmt.month(it.workout.startedAt) } }
            LazyColumn(
                Modifier.padding(padding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                grouped.forEach { (month, list) ->
                    stickyHeader(key = "h-$month") {
                        Text(
                            month, Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(vertical = 8.dp),
                            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    items(list.size, key = { list[it].workout.id }) { i ->
                        WorkoutCard(list[i], byId, settings, compact) { onOpen(list[i].workout.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkoutCard(w: WorkoutFull, exercises: Map<String, ExerciseEntity>, settings: AppSettings, compact: Boolean, onClick: () -> Unit) {
    val sets = w.entries.flatMap { it.sets }.filter { it.completed }
    val volume = sets.filter { it.type != SetType.WARMUP }.sumOf { it.weightKg * it.reps }
    val duration = (w.workout.finishedAt ?: w.workout.startedAt) - w.workout.startedAt
    AppCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(w.workout.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(end = 8.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(Fmt.relativeDay(w.workout.startedAt), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
            }
            Text(
                "${Fmt.durationShort(duration)} · ${Fmt.count(sets.size, "set")} · ${Fmt.volume(volume, settings.unit)}",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val entries = w.orderedEntries
            val muted = MaterialTheme.colorScheme.onSurfaceVariant
            val marks = SupersetMarks.ofEntries(entries)
            if (compact) {
                // the exercises of a superset read as one item, joined in the superset's color: "Bench Press + Row"
                val palette = List(SupersetMarks.SLOTS) { supersetColor(it) }
                val groups = ArrayList<MutableList<Int>>()
                entries.indices.forEach { i ->
                    if ((marks[i]?.position ?: 1) > 1 && groups.isNotEmpty()) groups.last().add(i) else groups.add(mutableListOf(i))
                }
                val named = groups.map { g -> g.mapNotNull { i -> exercises[entries[i].entry.exerciseId]?.displayName?.let { i to it } } }.filter { it.isNotEmpty() }
                if (named.isNotEmpty()) {
                    Text(
                        buildAnnotatedString {
                            named.take(4).forEachIndexed { gi, group ->
                                if (gi > 0) append(" · ")
                                group.forEachIndexed { k, (i, name) ->
                                    if (k > 0) withStyle(SpanStyle(color = palette[marks[i]?.slot ?: 0], fontWeight = FontWeight.Bold)) { append(" + ") }
                                    append(name)
                                }
                            }
                            if (named.size > 4) append(" +${named.size - 4}")
                        },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            } else if (entries.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                // a workout with supersets keeps a narrow column on the left for their bars; the rest line up with it
                val gutter = marks.any { it != null }
                // no gap between the rows, so the rows of one superset touch and their bars join up into a single one
                Column(Modifier.fillMaxWidth()) {
                    entries.forEachIndexed { i, e ->
                        val ex = exercises[e.entry.exerciseId]
                        val mark = marks[i]
                        val accent = mark?.let { supersetColor(it.slot) }
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
                            if (gutter) {
                                val top = if (mark?.position == 1) 2.dp else 0.dp
                                val bottom = if (mark != null && mark.position == mark.size) 2.dp else 0.dp
                                Box(Modifier.width(4.dp).fillMaxHeight().background(accent ?: Color.Transparent, RoundedCornerShape(top, top, bottom, bottom)))
                                Spacer(Modifier.width(8.dp))
                            }
                            Row(Modifier.weight(1f).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (accent != null) Icon(Icons.Filled.Link, "Superset", Modifier.padding(end = 4.dp).size(14.dp), tint = accent)
                                Text(
                                    if (ex == null) AnnotatedString("Unknown exercise") else buildAnnotatedString {
                                        append(ex.displayName)
                                        withStyle(SpanStyle(color = muted)) { append("  "); append(ex.equipmentLabel) }
                                    },
                                    Modifier.weight(1f).padding(end = 8.dp), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    Fmt.count(e.sets.count { it.completed }, "set"),
                                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
