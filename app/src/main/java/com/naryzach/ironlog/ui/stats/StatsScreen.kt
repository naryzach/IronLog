package com.naryzach.ironlog.ui.stats

import com.naryzach.ironlog.data.displayName
import com.naryzach.ironlog.data.equipmentLabel
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.naryzach.ironlog.AppContainer
import com.naryzach.ironlog.data.Muscle
import com.naryzach.ironlog.data.TrackType
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.db.SetRecord
import com.naryzach.ironlog.data.formatWeight
import com.naryzach.ironlog.data.repo.RoutineDraftItem
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.domain.Analytics
import com.naryzach.ironlog.domain.Overview
import com.naryzach.ironlog.ui.body.MuscleMap
import com.naryzach.ironlog.ui.body.muscleHeatColor
import com.naryzach.ironlog.ui.components.AppCard
import com.naryzach.ironlog.ui.components.BarChart
import com.naryzach.ironlog.ui.components.ChartPoint
import com.naryzach.ironlog.ui.components.EmptyState
import com.naryzach.ironlog.ui.components.ExerciseRow
import com.naryzach.ironlog.ui.components.Fmt
import com.naryzach.ironlog.ui.components.SectionTitle
import com.naryzach.ironlog.ui.components.StatTile
import com.naryzach.ironlog.ui.components.appViewModel
import com.naryzach.ironlog.ui.components.container
import com.naryzach.ironlog.ui.theme.extra
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.temporal.WeekFields
import java.util.Locale

class StatsViewModel(c: AppContainer) : ViewModel() {
    val settings: StateFlow<AppSettings> = c.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val exercises: StateFlow<Map<String, ExerciseEntity>> =
        c.exercises.exercises.map { l -> l.associateBy { it.id } }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val records: StateFlow<List<SetRecord>> = c.workouts.setRecords.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    // thousands of sets are crunched here, so keep it off the main thread (it used to stall tab switches)
    val overview: StateFlow<Overview?> = combine(
        c.workouts.setRecords,
        settings.map { it.oneRmFormula }.distinctUntilChanged(),
    ) { recs, formula ->
        Analytics.overview(
            recs,
            System.currentTimeMillis(),
            firstDay = WeekFields.of(Locale.getDefault()).firstDayOfWeek,
            formula = formula,
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

data class WeakSpotSuggestion(
    val targetMuscles: List<Pair<Muscle, Double>>,
    val exercises: List<Pair<Muscle, ExerciseEntity>>,
)

private fun buildWeakSpotSuggestion(
    muscleSets: Map<Muscle, Double>,
    exercises: Map<String, ExerciseEntity>,
    records: List<SetRecord>,
    target: Double,
): WeakSpotSuggestion {
    val allRankedAsc = Muscle.entries
        .map { it to (muscleSets[it] ?: 0.0) }
        .sortedWith(compareBy<Pair<Muscle, Double>> { it.second }.thenBy { it.first.ordinal })
    val weakMuscles = allRankedAsc.filter { it.second < target * 0.75 }.take(5).ifEmpty { allRankedAsc.take(5) }
    val weakSet = weakMuscles.map { it.first }.toSet()
    val loggedCounts = records.groupingBy { it.exerciseId }.eachCount()
    val available = exercises.values.filter { !it.isArchived }
    val chosenIds = HashSet<String>()
    val chosen = ArrayList<Pair<Muscle, ExerciseEntity>>()

    for ((muscle, _) in weakMuscles) {
        val candidate = available
            .filter { it.id !in chosenIds && muscle in it.primaryMuscles }
            .maxByOrNull { ex ->
                val primaryFirst = if (ex.primaryMuscles.firstOrNull() == muscle) 50 else 0
                val historyBonus = (loggedCounts[ex.id] ?: 0).coerceAtMost(40) * 2
                val coreSeedBonus = if (!ex.id.startsWith("lib_") && !ex.id.startsWith("csv_")) 25 else 0
                val multiWeakBonus = (ex.primaryMuscles + ex.secondaryMuscles).count { it != muscle && it in weakSet } * 12
                primaryFirst + historyBonus + coreSeedBonus + multiWeakBonus
            }
        if (candidate != null) {
            chosenIds.add(candidate.id)
            chosen.add(muscle to candidate)
        }
    }
    return WeakSpotSuggestion(weakMuscles, chosen)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StatsScreen(
    onOpenExercise: (String) -> Unit,
    onEditRoutine: (String) -> Unit = {},
    onOpenWorkout: (String) -> Unit = {},
) {
    val c = container()
    val vm = appViewModel { StatsViewModel(it) }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val records by vm.records.collectAsStateWithLifecycle()
    val overview by vm.overview.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var days by rememberSaveable { mutableIntStateOf(30) }
    var showAllMuscles by rememberSaveable { mutableStateOf(false) }
    var inspectMuscle by remember { mutableStateOf<Muscle?>(null) }
    var showSmartRoutineDialog by remember { mutableStateOf(false) }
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
                    Column(Modifier.clickable { showAllMuscles = !showAllMuscles }) {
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
                MuscleRanking(
                    muscleSets = muscleSets,
                    target = target,
                    expanded = showAllMuscles,
                    onToggleExpand = { showAllMuscles = !showAllMuscles },
                    onSelectMuscle = { inspectMuscle = it },
                    onBuildSmartRoutine = { showSmartRoutineDialog = true },
                )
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

        inspectMuscle?.let { muscle ->
            val setCounts = remember(records) { records.groupingBy { it.exerciseId }.eachCount() }
            val matchingExercises = remember(muscle, exercises, setCounts) {
                exercises.values
                    .filter { !it.isArchived && (muscle in it.primaryMuscles || muscle in it.secondaryMuscles) }
                    .sortedWith(
                        compareByDescending<ExerciseEntity> { muscle in it.primaryMuscles }
                            .thenByDescending { setCounts[it.id] ?: 0 }
                            .thenBy { it.name },
                    )
            }
            ModalBottomSheet(
                onDismissRequest = { inspectMuscle = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            ) {
                val setsDone = muscleSets[muscle] ?: 0.0
                Column(Modifier.padding(bottom = 24.dp)) {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                        Text("${muscle.label} (${muscle.group.label})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "${formatWeight(setsDone)} hard sets in the last $days days (target ~${formatWeight(Math.round(target).toDouble())} sets)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    LazyColumn(Modifier.height(380.dp)) {
                        items(matchingExercises.take(30), key = { it.id }) { ex ->
                            val count = setCounts[ex.id] ?: 0
                            ExerciseRow(
                                exercise = ex,
                                onClick = {
                                    inspectMuscle = null
                                    onOpenExercise(ex.id)
                                },
                                trailing = {
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            if (muscle in ex.primaryMuscles) "Primary" else "Secondary",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (muscle in ex.primaryMuscles) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        if (count > 0) {
                                            Text("$count sets logged", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        if (showSmartRoutineDialog) {
            WeakSpotRoutineDialog(
                days = days,
                onDismiss = { showSmartRoutineDialog = false },
                onEditRoutine = onEditRoutine,
                onOpenWorkout = onOpenWorkout,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeakSpotRoutineDialog(
    days: Int = 30,
    onDismiss: () -> Unit,
    onEditRoutine: (String) -> Unit,
    onOpenWorkout: (String) -> Unit,
) {
    val c = container()
    val exercisesList by c.exercises.exercises.collectAsStateWithLifecycle(initialValue = emptyList())
    val exercises = remember(exercisesList) { exercisesList.associateBy { it.id } }
    val records by c.workouts.setRecords.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    val target = 10.0 * days / 7.0
    val muscleSets = remember(records, exercises, days) { Analytics.muscleSets(records, exercises, System.currentTimeMillis(), days) }
    val suggestion = remember(muscleSets, exercises, records, target) {
        buildWeakSpotSuggestion(muscleSets, exercises, records, target)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Smart weak-spot routine") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Targets your least-worked muscle groups from the last $days days using your preferred exercises and staple movements:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    suggestion.targetMuscles.forEach { (m, sets) ->
                        SuggestionChip(
                            onClick = {},
                            label = { Text("${m.label}: ${formatWeight(sets)} sets", style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                HorizontalDivider()
                suggestion.exercises.forEach { (muscle, ex) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(ex.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${muscle.label} · ${ex.equipmentLabel} · ${if (ex.trackType == TrackType.DURATION) "3 × 60s" else "3 × 8–12"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = {
                        scope.launch {
                            val items = suggestion.exercises.map { (_, ex) ->
                                RoutineDraftItem(
                                    exerciseId = ex.id,
                                    targetSets = 3,
                                    repsMin = if (ex.trackType == TrackType.DURATION) 45 else 8,
                                    repsMax = if (ex.trackType == TrackType.DURATION) 60 else 12,
                                )
                            }
                            val focusNames = suggestion.targetMuscles.take(3).joinToString(", ") { it.first.label }
                            val routineId = c.routines.save(
                                id = null,
                                name = "Weak Spot Focus ($focusNames)",
                                notes = "Auto-generated to target least-worked muscles over the last $days days.",
                                items = items,
                            )
                            onDismiss()
                            onEditRoutine(routineId)
                        }
                    },
                ) { Text("Save & edit") }
                Button(
                    onClick = {
                        scope.launch {
                            val items = suggestion.exercises.map { (_, ex) ->
                                RoutineDraftItem(
                                    exerciseId = ex.id,
                                    targetSets = 3,
                                    repsMin = if (ex.trackType == TrackType.DURATION) 45 else 8,
                                    repsMax = if (ex.trackType == TrackType.DURATION) 60 else 12,
                                )
                            }
                            val focusNames = suggestion.targetMuscles.take(3).joinToString(", ") { it.first.label }
                            val routineId = c.routines.save(
                                id = null,
                                name = "Weak Spot Focus ($focusNames)",
                                notes = "Auto-generated to target least-worked muscles over the last $days days.",
                                items = items,
                            )
                            val workoutId = c.workouts.startFromRoutine(routineId)
                            onDismiss()
                            onOpenWorkout(workoutId)
                        }
                    },
                ) { Text("Start now") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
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
private fun MuscleRanking(
    muscleSets: Map<Muscle, Double>,
    target: Double,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onSelectMuscle: (Muscle) -> Unit,
    onBuildSmartRoutine: () -> Unit,
) {
    val allRanked = remember(muscleSets) {
        Muscle.entries
            .map { it to (muscleSets[it] ?: 0.0) }
            .sortedWith(compareByDescending<Pair<Muscle, Double>> { it.second }.thenBy { it.first.label })
    }
    val shown = if (expanded) allRanked else allRanked.filter { it.second > 0.0 }.take(8).ifEmpty { allRanked.take(8) }
    val max = (allRanked.firstOrNull()?.second ?: 1.0).coerceAtLeast(1.0)
    val extra = MaterialTheme.extra

    AppCard(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).clickable(onClick = onToggleExpand),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (expanded) "All ${Muscle.entries.size} muscle groups (most to least worked)"
                        else "Top worked muscles (tap to see all ${Muscle.entries.size} & weak spots)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (expanded) {
                        Text(
                            "Tap any muscle to see exercises that target it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Icon(
                    if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Show fewer muscles" else "Show all muscles",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }

            shown.forEach { (m, sets) ->
                val ratio = (sets / target).coerceIn(0.0, 1.0).toFloat()
                val barColor = muscleHeatColor(ratio, extra.muscleIdle, extra.muscleWarm, extra.muscleHot)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { if (expanded) onSelectMuscle(m) else onToggleExpand() }
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(0.38f)) {
                        Text(
                            m.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (sets < target * 0.35 && expanded) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (sets <= 0.0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        )
                        if (expanded) {
                            Text(
                                if (sets <= 0.0) "${m.group.label} · unworked"
                                else if (sets < target * 0.4) "${m.group.label} · needs work"
                                else m.group.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sets < target * 0.4) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Box(Modifier.weight(0.47f).height(10.dp).background(extra.muscleIdle.copy(alpha = 0.35f), RoundedCornerShape(5.dp))) {
                        if (sets > 0.0) {
                            Box(
                                Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth((sets / max).toFloat().coerceIn(0.04f, 1f))
                                    .background(barColor, RoundedCornerShape(5.dp)),
                            )
                        }
                    }
                    Text(
                        formatWeight(sets),
                        Modifier.weight(0.15f),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (sets <= 0.0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.End,
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    OutlinedButton(
                        onClick = onBuildSmartRoutine,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.AutoAwesome, null, Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Build smart routine for weak spots")
                    }
                }
            }
        }
    }
}

