package com.ryang.ironlog.ui.history

import com.ryang.ironlog.data.displayName
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ryang.ironlog.data.SetType
import com.ryang.ironlog.data.db.WorkoutFull
import com.ryang.ironlog.data.settings.AppSettings
import com.ryang.ironlog.ui.components.EmptyState
import com.ryang.ironlog.ui.components.Fmt
import com.ryang.ironlog.ui.components.TimeframeBar
import com.ryang.ironlog.ui.components.rememberTimeframe
import java.time.LocalDate
import com.ryang.ironlog.ui.components.container
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import com.ryang.ironlog.ui.components.AppCard

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HistoryScreen(onOpen: (String) -> Unit) {
    val c = container()
    val workouts by c.workouts.finishedWorkouts.collectAsStateWithLifecycle(initialValue = emptyList())
    val exercises by c.exercises.exercises.collectAsStateWithLifecycle(initialValue = emptyList())
    val settings by c.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val names = remember(exercises) { exercises.associate { it.id to it.displayName } }
    val scope = rememberCoroutineScope()
    val zone = remember { ZoneId.systemDefault() }
    val (timeframe, setTimeframe) = rememberTimeframe("history")
    val shown = remember(workouts, timeframe) {
        val today = LocalDate.now(zone)
        workouts.filter { timeframe.contains(Instant.ofEpochMilli(it.workout.startedAt).atZone(zone).toLocalDate(), today) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("History") },
                actions = {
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
            Column(Modifier.padding(padding)) {
                TimeframeBar(timeframe, setTimeframe, Modifier.padding(top = 4.dp))
                if (!timeframe.isAll) {
                    val sets = shown.sumOf { w -> w.entries.sumOf { e -> e.sets.count { it.completed } } }
                    val volume = shown.sumOf { w -> w.entries.sumOf { e -> e.sets.filter { it.completed && it.type != SetType.WARMUP }.sumOf { it.weightKg * it.reps } } }
                    Text(
                        "${Fmt.count(shown.size, "workout")} · ${Fmt.count(sets, "set")} · ${Fmt.volume(volume, settings.unit)}",
                        Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (shown.isEmpty()) {
                    EmptyState(Icons.Filled.History, "Nothing in this range", "Try a longer timeframe or pick different dates.")
                } else {
                    val grouped = remember(shown) { shown.groupBy { Fmt.month(it.workout.startedAt) } }
                    LazyColumn(
                        Modifier.weight(1f),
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
                                WorkoutCard(list[i], names, settings) { onOpen(list[i].workout.id) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkoutCard(w: WorkoutFull, names: Map<String, String>, settings: AppSettings, onClick: () -> Unit) {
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
                Text(Fmt.relativeDayYear(w.workout.startedAt), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
            }
            Text(
                "${Fmt.durationShort(duration)} · ${Fmt.count(sets.size, "set")} · ${Fmt.volume(volume, settings.unit)}",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val exerciseNames = w.orderedEntries.mapNotNull { names[it.entry.exerciseId] }
            if (exerciseNames.isNotEmpty()) {
                Text(
                    exerciseNames.take(4).joinToString(" · ") + if (exerciseNames.size > 4) " +${exerciseNames.size - 4}" else "",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
