package com.ryang.ironlog.ui.stats

import com.ryang.ironlog.data.displayName
import com.ryang.ironlog.data.equipmentLabel
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.ryang.ironlog.AppContainer
import com.ryang.ironlog.data.Muscle
import com.ryang.ironlog.data.db.ExerciseEntity
import com.ryang.ironlog.data.db.SetRecord
import com.ryang.ironlog.data.settings.AppSettings
import com.ryang.ironlog.domain.Analytics
import com.ryang.ironlog.domain.Overview
import com.ryang.ironlog.ui.body.MuscleMap
import com.ryang.ironlog.ui.components.BarChart
import com.ryang.ironlog.ui.components.ChartPoint
import com.ryang.ironlog.ui.components.EmptyState
import com.ryang.ironlog.ui.components.Fmt
import com.ryang.ironlog.ui.components.SectionTitle
import com.ryang.ironlog.ui.components.StatTile
import com.ryang.ironlog.ui.components.appViewModel
import com.ryang.ironlog.ui.theme.extra
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.temporal.WeekFields
import java.util.Locale
import com.ryang.ironlog.ui.components.AppCard

class StatsViewModel(c: AppContainer) : ViewModel() {
    val settings: StateFlow<AppSettings> = c.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val exercises: StateFlow<Map<String, ExerciseEntity>> =
        c.exercises.exercises.map { l -> l.associateBy { it.id } }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val records: StateFlow<List<SetRecord>> = c.workouts.setRecords.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    // thousands of sets are crunched here, so keep it off the main thread (it used to stall tab switches)
    val overview: StateFlow<Overview?> = c.workouts.setRecords.map {
        Analytics.overview(it, System.currentTimeMillis(), firstDay = WeekFields.of(Locale.getDefault()).firstDayOfWeek)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(onOpenExercise: (String) -> Unit) {
    val vm = appViewModel { StatsViewModel(it) }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val records by vm.records.collectAsStateWithLifecycle()
    val overview by vm.overview.collectAsStateWithLifecycle()
    var days by remember { mutableIntStateOf(30) }
    val o = overview

    Scaffold(topBar = { TopAppBar(title = { Text("Stats") }) }) { padding ->
        if (o == null || o.totalWorkouts == 0) {
            EmptyState(Icons.AutoMirrored.Filled.ShowChart, "Nothing to chart yet", "Finish a workout and your progress, volume and muscle balance show up here.", Modifier.padding(padding))
            return@Scaffold
        }
        val muscleSets = remember(records, exercises, days) { Analytics.muscleSets(records, exercises, System.currentTimeMillis(), days) }
        val perWeekTarget = 10.0
        val target = perWeekTarget * days / 7.0
        val heat = remember(muscleSets, days) { Muscle.entries.associateWith { ((muscleSets[it] ?: 0.0) / target).coerceIn(0.0, 1.0).toFloat() } }
        val trainedExercises = remember(records, exercises) {
            records.groupingBy { it.exerciseId }.eachCount().entries.sortedByDescending { it.value }.take(8).mapNotNull { (id, n) -> exercises[id]?.let { it to n } }
        }

        LazyColumn(
            Modifier.padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Workouts", "${o.totalWorkouts}", Modifier.weight(1f), "${o.workoutsLast30Days} in 30 days")
                    StatTile("Streak", "${o.currentStreakWeeks} wk", Modifier.weight(1f), "best ${o.longestStreakWeeks} wk")
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Total volume", Fmt.volume(o.totalVolumeKg, settings.unit), Modifier.weight(1f))
                    StatTile("Total sets", "${o.totalSets}", Modifier.weight(1f))
                }
            }
            item {
                SectionTitle("Workouts per week")
                ChartCard {
                    BarChart(o.weeks.map { ChartPoint(Fmt.shortDay(it.weekStart), it.workouts.toDouble()) }, labelEvery = 3)
                }
            }
            item {
                SectionTitle("Weekly volume (${settings.unit.label})")
                ChartCard {
                    BarChart(o.weeks.map { ChartPoint(Fmt.shortDay(it.weekStart), settings.unit.fromKg(it.volumeKg)) }, labelEvery = 3, barColor = MaterialTheme.colorScheme.secondary)
                }
            }
            item {
                SectionTitle("Muscle balance")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(7 to "7 days", 30 to "30 days", 90 to "90 days").forEach { (d, label) ->
                        FilterChip(selected = days == d, onClick = { days = d }, label = { Text(label) })
                    }
                }
                ChartCard {
                    Column {
                        MuscleMap(Modifier.fillMaxWidth(0.85f).align(Alignment.CenterHorizontally), heat = heat)
                        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Less", style = MaterialTheme.typography.labelSmall)
                            val e = MaterialTheme.extra
                            Box(
                                Modifier.weight(1f).height(8.dp).background(
                                    androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(e.muscleIdle, e.muscleWarm, e.muscleHot)), RoundedCornerShape(4.dp),
                                ),
                            )
                            Text("More", style = MaterialTheme.typography.labelSmall)
                        }
                        Text(
                            "Colour compares your hard sets (warm-ups excluded) with about ${perWeekTarget.toInt()} per muscle per week.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                MuscleRanking(muscleSets)
            }
            if (o.recentPrs.isNotEmpty()) item {
                SectionTitle("Recent personal records")
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    o.recentPrs.take(8).forEach { pr ->
                        val name = exercises[pr.exerciseId]?.displayName ?: "Exercise"
                        Row(
                            Modifier.fillMaxWidth().clickable { onOpenExercise(pr.exerciseId) }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(Icons.Filled.EmojiEvents, null, tint = MaterialTheme.colorScheme.tertiary)
                            Column(Modifier.weight(1f)) {
                                Text(name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    (exercises[pr.exerciseId]?.equipmentLabel?.let { "$it · " } ?: "") + "${Fmt.weight(pr.weightKg, settings.unit)} × ${pr.reps}" + (pr.e1rmKg?.let { " · est. 1RM ${Fmt.weightRounded(it, settings.unit)}" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(Fmt.shortDayYear(pr.date), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (trainedExercises.isNotEmpty()) item {
                SectionTitle("Exercise progress")
                Column {
                    trainedExercises.forEach { (ex, n) ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onOpenExercise(ex.id) }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(ex.displayName, fontWeight = FontWeight.Medium)
                                Text(ex.equipmentLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("$n sets", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                            Icon(Icons.AutoMirrored.Filled.ShowChart, null, Modifier.padding(start = 8.dp), tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            item { Box(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun ChartCard(content: @Composable () -> Unit) {
    AppCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    ) { Box(Modifier.padding(16.dp)) { content() } }
}

@Composable
private fun MuscleRanking(muscleSets: Map<Muscle, Double>) {
    val ranked = muscleSets.entries.sortedByDescending { it.value }.take(8)
    if (ranked.isEmpty()) return
    val max = ranked.first().value.coerceAtLeast(1.0)
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ranked.forEach { (m, sets) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(m.label, Modifier.padding(end = 4.dp).weight(0.35f), style = MaterialTheme.typography.bodyMedium)
                Box(Modifier.weight(0.5f).height(10.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(5.dp))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth((sets / max).toFloat().coerceIn(0.02f, 1f)).background(MaterialTheme.extra.muscleHot, RoundedCornerShape(5.dp)))
                }
                Text(com.ryang.ironlog.data.formatWeight(sets), Modifier.weight(0.15f), style = MaterialTheme.typography.labelMedium, textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
        }
    }
}
