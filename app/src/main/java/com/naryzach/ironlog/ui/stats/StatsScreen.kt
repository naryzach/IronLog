package com.naryzach.ironlog.ui.stats

import com.naryzach.ironlog.data.displayName
import com.naryzach.ironlog.data.equipmentLabel
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Color
import com.naryzach.ironlog.domain.VolumeLandmarks
import com.naryzach.ironlog.domain.VolumeZone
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
import com.naryzach.ironlog.domain.WeakSpots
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
    var days by rememberSaveable { mutableIntStateOf(0) }
    var showAllMuscles by rememberSaveable { mutableStateOf(false) }
    var inspectMuscle by remember { mutableStateOf<Muscle?>(null) }
    var showSmartRoutineDialog by remember { mutableStateOf(false) }
    val o = overview

    Scaffold(topBar = { TopAppBar(title = { Text("Stats") }) }) { padding ->
        if (o == null || o.totalWorkouts == 0) {
            EmptyState(Icons.AutoMirrored.Filled.ShowChart, "Nothing to chart yet", "Finish a workout and your progress, volume and muscle balance show up here.", Modifier.padding(padding))
            return@Scaffold
        }
        val secondaryWeight = if (settings.countSecondaryMusclesHalf) 0.5 else 0.0
        val firstDayOfWeek = remember { WeekFields.of(Locale.getDefault()).firstDayOfWeek }
        val muscleSets = remember(records, exercises, days, secondaryWeight, firstDayOfWeek) {
            val now = System.currentTimeMillis()
            if (days == 0) {
                Analytics.currentWeekMuscleSets(records, exercises, now, firstDayOfWeek, secondaryWeight = secondaryWeight)
            } else {
                Analytics.muscleSets(records, exercises, now, days, secondaryWeight = secondaryWeight)
            }
        }
        val weeksInPeriod = if (days <= 7) 1.0 else days / 7.0
        val weeklyMuscleSets = remember(muscleSets, weeksInPeriod) {
            Muscle.entries.associateWith { (muscleSets[it] ?: 0.0) / weeksInPeriod }
        }
        val effectiveDays = if (days == 0) 7 else days
        val target = 10.0 * effectiveDays / 7.0
        val heat = remember(weeklyMuscleSets) {
            Muscle.entries.associateWith { m ->
                val lm = VolumeLandmarks.of(m)
                ((weeklyMuscleSets[m] ?: 0.0) / lm.mavHigh.toDouble()).coerceIn(0.0, 1.0).toFloat()
            }
        }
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
                SectionTitle("Muscle balance & weekly volume")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(0 to "This week", 7 to "7 days", 30 to "30 days", 90 to "90 days").forEach { (d, label) ->
                        FilterChip(selected = days == d, onClick = { days = d }, label = { Text(label) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)) {
                    FilterChip(
                        selected = settings.countSecondaryMusclesHalf,
                        onClick = { scope.launch { c.settings.setCountSecondaryMusclesHalf(true) } },
                        label = { Text("Direct + 0.5× sec") },
                    )
                    FilterChip(
                        selected = !settings.countSecondaryMusclesHalf,
                        onClick = { scope.launch { c.settings.setCountSecondaryMusclesHalf(false) } },
                        label = { Text("Direct only") },
                    )
                }
                ChartCard {
                    Column(Modifier.clickable { showAllMuscles = !showAllMuscles }) {
                        MuscleMap(Modifier.fillMaxWidth(0.85f).align(Alignment.CenterHorizontally), heat = heat)
                        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Below MEV", style = MaterialTheme.typography.labelSmall)
                            val e = MaterialTheme.extra
                            Box(
                                Modifier.weight(1f).height(8.dp).background(
                                    androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(e.muscleIdle, e.muscleWarm, e.muscleHot)), RoundedCornerShape(4.dp),
                                ),
                            )
                            Text("MAV+", style = MaterialTheme.typography.labelSmall)
                        }
                        Text(
                            "Primary = 1 set, secondary = ${if (settings.countSecondaryMusclesHalf) "0.5 sets" else "0 sets"} (warm-ups excluded). Compared against weekly MEV / MAV / MRV landmarks.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                MuscleRanking(
                    muscleSets = weeklyMuscleSets,
                    isWeeklyAverage = days > 7,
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
                val weeklyDone = weeklyMuscleSets[muscle] ?: 0.0
                val lm = VolumeLandmarks.of(muscle)
                val zone = VolumeLandmarks.zoneFor(weeklyDone, lm)
                Column(Modifier.padding(bottom = 24.dp)) {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                        Text("${muscle.label} (${muscle.group.label})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            if (days <= 7) "${formatWeight(weeklyDone)} weekly sets · ${zone.label}"
                            else "${formatWeight(weeklyDone)} sets/wk (${formatWeight(setsDone)} over $days days) · ${zone.label}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "Weekly landmarks: MEV ${lm.mev} · MAV ${lm.mavLow}–${lm.mavHigh} · MRV ${lm.mrv}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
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
                days = effectiveDays,
                secondaryWeight = secondaryWeight,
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
    secondaryWeight: Double = 0.5,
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
    val muscleSets = remember(records, exercises, days, secondaryWeight) {
        Analytics.muscleSets(records, exercises, System.currentTimeMillis(), days, secondaryWeight = secondaryWeight)
    }
    val loggedCounts = remember(records) { records.groupingBy { it.exerciseId }.eachCount() }
    val suggestion = remember(muscleSets, exercisesList, loggedCounts, target) {
        WeakSpots.suggest(muscleSets, exercisesList, loggedCounts, target)
    }
    // with nothing logged lately every muscle looks equally neglected, so say that instead of pretending to know
    val nothingLately = muscleSets.values.none { it > 0.0 }
    val focusName = "Weak Spot Focus (${suggestion.targetMuscles.take(3).joinToString(", ") { it.first.label }})"
    fun items() = suggestion.exercises.map { (_, ex) ->
        RoutineDraftItem(
            exerciseId = ex.id,
            targetSets = 3,
            repsMin = if (ex.trackType == TrackType.DURATION) 45 else 8,
            repsMax = if (ex.trackType == TrackType.DURATION) 60 else 12,
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Smart weak-spot routine") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (nothingLately) "You haven't logged anything in the last $days days, so no muscle stands out yet. This is a balanced starting point made of common exercises:"
                    else "Targets your least-worked muscle groups from the last $days days using your preferred exercises and staple movements:",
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
                // "Save & edit" is the one that keeps a routine; "Start now" is a one-off and leaves "Your routines" alone
                FilledTonalButton(
                    enabled = suggestion.exercises.isNotEmpty(),
                    onClick = {
                        scope.launch {
                            val routineId = c.routines.save(
                                id = null,
                                name = focusName,
                                notes = "Auto-generated to target least-worked muscles over the last $days days.",
                                items = items(),
                            )
                            onDismiss()
                            onEditRoutine(routineId)
                        }
                    },
                ) { Text("Save & edit") }
                Button(
                    enabled = suggestion.exercises.isNotEmpty(),
                    onClick = {
                        scope.launch {
                            val workoutId = c.workouts.startFromItems(focusName, items())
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
    isWeeklyAverage: Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onSelectMuscle: (Muscle) -> Unit,
    onBuildSmartRoutine: () -> Unit,
) {
    val allRanked = remember(muscleSets) {
        Muscle.entries
            .map { m -> m to (muscleSets[m] ?: 0.0) }
            .sortedWith(compareByDescending<Pair<Muscle, Double>> { it.second }.thenBy { it.first.label })
    }
    val zoneCounts = remember(allRanked) {
        allRanked.groupingBy { (m, sets) -> VolumeLandmarks.zoneFor(sets, VolumeLandmarks.of(m)) }.eachCount()
    }
    val shown = if (expanded) allRanked else allRanked.filter { it.second > 0.0 }.take(8).ifEmpty { allRanked.take(8) }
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
                        if (expanded) "All ${Muscle.entries.size} muscle groups · MEV / MAV / MRV"
                        else "Weekly volume vs MEV / MAV / MRV (tap for all ${Muscle.entries.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val inMav = (zoneCounts[VolumeZone.MAV_OPTIMAL] ?: 0) + (zoneCounts[VolumeZone.HIGH_MAV] ?: 0)
                    val mev = zoneCounts[VolumeZone.MEV_TO_MAV] ?: 0
                    val overMrv = zoneCounts[VolumeZone.OVER_MRV] ?: 0
                    val summaryParts = buildList {
                        add("$inMav in MAV")
                        if (mev > 0) add("$mev MEV–MAV")
                        if (overMrv > 0) add("$overMrv over MRV")
                    }
                    Text(
                        summaryParts.joinToString(" · ") + if (expanded) " · tap a muscle for exercises" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Show fewer muscles" else "Show all muscles",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }

            shown.forEach { (m, weeklySets) ->
                val lm = VolumeLandmarks.of(m)
                val zone = VolumeLandmarks.zoneFor(weeklySets, lm)
                val zoneColor = when (zone) {
                    VolumeZone.BELOW_MEV -> MaterialTheme.colorScheme.onSurfaceVariant
                    VolumeZone.MEV_TO_MAV -> extra.muscleWarm
                    VolumeZone.MAV_OPTIMAL -> MaterialTheme.colorScheme.primary
                    VolumeZone.HIGH_MAV -> extra.muscleHot
                    VolumeZone.OVER_MRV -> MaterialTheme.colorScheme.error
                }
                val scaleMax = (lm.mrv * 1.15f).coerceAtLeast(1f)

                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { if (expanded) onSelectMuscle(m) else onToggleExpand() }
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(0.40f)) {
                        Text(
                            m.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (zone == VolumeZone.OVER_MRV || (zone == VolumeZone.BELOW_MEV && expanded)) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (weeklySets <= 0.0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            if (expanded) "${zone.label} · ${lm.mev}/${lm.mavLow}–${lm.mavHigh}/${lm.mrv}" else zone.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = zoneColor,
                        )
                    }
                    BoxWithConstraints(
                        Modifier
                            .weight(0.42f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(extra.muscleIdle.copy(alpha = 0.25f)),
                    ) {
                        val trackW = maxWidth
                        // Shaded MAV zone band
                        val mavStartFrac = (lm.mavLow / scaleMax).coerceIn(0f, 1f)
                        val mavEndFrac = (lm.mavHigh / scaleMax).coerceIn(mavStartFrac, 1f)
                        Box(
                            Modifier
                                .offset(x = trackW * mavStartFrac)
                                .width(trackW * (mavEndFrac - mavStartFrac))
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                        )
                        // Current volume bar
                        if (weeklySets > 0.0) {
                            val fillFrac = (weeklySets.toFloat() / scaleMax).coerceIn(0.03f, 1f)
                            Box(
                                Modifier
                                    .fillMaxHeight()
                                    .width(trackW * fillFrac)
                                    .background(zoneColor, RoundedCornerShape(6.dp)),
                            )
                        }
                        // MEV & MRV marker ticks
                        val mevFrac = (lm.mev / scaleMax).coerceIn(0f, 1f)
                        val mrvFrac = (lm.mrv / scaleMax).coerceIn(0f, 0.99f)
                        Box(
                            Modifier
                                .offset(x = trackW * mevFrac)
                                .width(1.5.dp)
                                .fillMaxHeight()
                                .background(Color.White.copy(alpha = 0.65f)),
                        )
                        Box(
                            Modifier
                                .offset(x = trackW * mrvFrac)
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.85f)),
                        )
                    }
                    Text(
                        if (isWeeklyAverage) "${formatWeight(weeklySets)}/w" else formatWeight(weeklySets),
                        Modifier.weight(0.18f),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (weeklySets <= 0.0) MaterialTheme.colorScheme.onSurfaceVariant else zoneColor,
                        textAlign = TextAlign.End,
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Bar markers: white tick = MEV, shaded band = MAV target range, red tick = MRV.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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

