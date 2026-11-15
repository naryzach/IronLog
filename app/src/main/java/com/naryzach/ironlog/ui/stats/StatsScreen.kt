package com.naryzach.ironlog.ui.stats

import com.naryzach.ironlog.data.displayName
import com.naryzach.ironlog.data.equipmentLabel
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import com.naryzach.ironlog.data.settings.VolumeSortOrder
import com.naryzach.ironlog.domain.VolumeLandmarks
import com.naryzach.ironlog.domain.VolumeZone
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import java.time.format.TextStyle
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
        settings.map { it.oneRmFormula to it.effectiveFirstDayOfWeek() }.distinctUntilChanged(),
    ) { recs, (formula, firstDay) ->
        Analytics.overview(
            recs,
            System.currentTimeMillis(),
            firstDay = firstDay,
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
        val useLandmarks = settings.volumeLandmarksEnabled
        val selectedDays = if (!useLandmarks && days == 0) 30 else days
        val secondaryWeight = if (settings.countSecondaryMusclesHalf) 0.5 else 0.0
        val excludedSecondary = remember(settings.excludedSecondaryMuscles) {
            settings.excludedSecondaryMuscles.mapNotNull { n -> Muscle.entries.firstOrNull { it.name == n } }.toSet()
        }
        val firstDayOfWeek = settings.effectiveFirstDayOfWeek()
        val firstDayShort = remember(firstDayOfWeek) { firstDayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
        val muscleSets = remember(records, exercises, selectedDays, secondaryWeight, excludedSecondary, firstDayOfWeek) {
            val now = System.currentTimeMillis()
            if (selectedDays == 0) {
                Analytics.currentWeekMuscleSets(
                    records, exercises, now, firstDayOfWeek,
                    secondaryWeight = secondaryWeight, excludedSecondary = excludedSecondary,
                )
            } else {
                Analytics.muscleSets(
                    records, exercises, now, selectedDays,
                    secondaryWeight = secondaryWeight, excludedSecondary = excludedSecondary,
                )
            }
        }
        val weeksInPeriod = if (selectedDays <= 7) 1.0 else selectedDays / 7.0
        val weeklyMuscleSets = remember(muscleSets, weeksInPeriod) {
            Muscle.entries.associateWith { (muscleSets[it] ?: 0.0) / weeksInPeriod }
        }
        val effectiveDays = if (selectedDays == 0) 7 else selectedDays
        val perWeekTarget = 10.0
        val target = perWeekTarget * effectiveDays / 7.0
        val heat = remember(muscleSets, weeklyMuscleSets, target, useLandmarks) {
            Muscle.entries.associateWith { m ->
                if (useLandmarks) {
                    val lm = VolumeLandmarks.of(m)
                    ((weeklyMuscleSets[m] ?: 0.0) / lm.mavHigh.toDouble()).coerceIn(0.0, 1.0).toFloat()
                } else {
                    ((muscleSets[m] ?: 0.0) / target).coerceIn(0.0, 1.0).toFloat()
                }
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
                SectionTitle(if (useLandmarks) "Muscle balance & weekly volume" else "Muscle balance")
                val windowOptions = remember(useLandmarks, firstDayShort) {
                    if (useLandmarks) {
                        listOf(0 to "This week ($firstDayShort)", 7 to "7 days", 30 to "30 days", 90 to "90 days")
                    } else {
                        listOf(7 to "7 days", 30 to "30 days", 90 to "90 days")
                    }
                }
                VolumeWindowDropdown(
                    selectedDays = selectedDays,
                    options = windowOptions,
                    onSelect = { days = it },
                )
                if (useLandmarks) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)) {
                        FilterChip(
                            selected = settings.countSecondaryMusclesHalf,
                            onClick = { scope.launch { c.settings.setCountSecondaryMusclesHalf(true) } },
                            label = {
                                Text(
                                    if (excludedSecondary.isEmpty()) "Direct + 0.5× sec"
                                    else "Direct + 0.5× sec (${Muscle.entries.size - excludedSecondary.size}/${Muscle.entries.size})",
                                )
                            },
                        )
                        FilterChip(
                            selected = !settings.countSecondaryMusclesHalf,
                            onClick = { scope.launch { c.settings.setCountSecondaryMusclesHalf(false) } },
                            label = { Text("Direct only") },
                        )
                    }
                }
                ChartCard {
                    Column(Modifier.clickable { showAllMuscles = !showAllMuscles }) {
                        MuscleMap(Modifier.fillMaxWidth(0.85f).align(Alignment.CenterHorizontally), heat = heat)
                        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (useLandmarks) "Below MEV" else "Less", style = MaterialTheme.typography.labelSmall)
                            val e = MaterialTheme.extra
                            Box(
                                Modifier.weight(1f).height(8.dp).background(
                                    androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(e.muscleIdle, e.muscleWarm, e.muscleHot)), RoundedCornerShape(4.dp),
                                ),
                            )
                            Text(if (useLandmarks) "MAV+" else "More", style = MaterialTheme.typography.labelSmall)
                        }
                        Text(
                            if (useLandmarks) {
                                val secNote = when {
                                    !settings.countSecondaryMusclesHalf -> "0 secondary"
                                    excludedSecondary.isEmpty() -> "0.5 secondary"
                                    else -> "0.5 secondary (${Muscle.entries.size - excludedSecondary.size}/${Muscle.entries.size} muscles)"
                                }
                                val windowNote = if (selectedDays == 0) "This week resets every $firstDayShort." else if (selectedDays == 7) "Rolling 7-day window." else "Rolling $selectedDays-day average per week (/w)."
                                "Primary = 1 set, $secNote (warm-ups excluded). $windowNote"
                            } else {
                                "Colour compares your hard sets (warm-ups excluded) with about ${perWeekTarget.toInt()} per muscle per week."
                            },
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                MuscleRanking(
                    muscleSets = if (useLandmarks) weeklyMuscleSets else muscleSets,
                    useLandmarks = useLandmarks,
                    sortOrder = settings.volumeSortOrder,
                    target = target,
                    isWeeklyAverage = selectedDays > 7,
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
                        if (useLandmarks) {
                            Text(
                                if (selectedDays <= 7) "${formatWeight(weeklyDone)} weekly sets · ${zone.label}"
                                else "${formatWeight(weeklyDone)} sets/wk (${formatWeight(setsDone)} over $selectedDays days) · ${zone.label}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "Weekly landmarks: MEV ${lm.mev} · MAV ${lm.mavLow}–${lm.mavHigh} · MRV ${lm.mrv}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        } else {
                            Text(
                                "${formatWeight(setsDone)} hard sets in the last $selectedDays days (target ~${formatWeight(Math.round(target).toDouble())} sets)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (settings.countSecondaryMusclesHalf) {
                            val secIncluded = muscle !in excludedSecondary
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                                    .clickable { scope.launch { c.settings.setMuscleSecondaryIncluded(muscle, !secIncluded) } },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text("Count secondary work (0.5×)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        if (secIncluded) "Assisting sets (e.g. secondary role) add 0.5 sets to ${muscle.label}."
                                        else "Excluded: only exercises targeting ${muscle.label} directly count.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = secIncluded,
                                    onCheckedChange = { scope.launch { c.settings.setMuscleSecondaryIncluded(muscle, it) } },
                                )
                            }
                        }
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
                excludedSecondary = excludedSecondary,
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
    excludedSecondary: Set<Muscle> = emptySet(),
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
    val muscleSets = remember(records, exercises, days, secondaryWeight, excludedSecondary) {
        Analytics.muscleSets(records, exercises, System.currentTimeMillis(), days, secondaryWeight = secondaryWeight, excludedSecondary = excludedSecondary)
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
private fun VolumeWindowDropdown(
    selectedDays: Int,
    options: List<Pair<Int, String>>,
    onSelect: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val currentLabel = options.firstOrNull { it.first == selectedDays }?.second ?: options.first().second

    Box {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.Filled.DateRange,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = currentLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Icon(
                    if (expanded) Icons.Filled.ArrowDropUp else Icons.Filled.ArrowDropDown,
                    contentDescription = "Select timeframe",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { (d, label) ->
                val isSelected = selectedDays == d
                DropdownMenuItem(
                    text = {
                        Text(
                            text = label,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    trailingIcon = if (isSelected) {
                        { Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary) }
                    } else null,
                    onClick = {
                        expanded = false
                        onSelect(d)
                    },
                )
            }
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
private fun MuscleRanking(
    muscleSets: Map<Muscle, Double>,
    useLandmarks: Boolean,
    sortOrder: VolumeSortOrder,
    target: Double,
    isWeeklyAverage: Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onSelectMuscle: (Muscle) -> Unit,
    onBuildSmartRoutine: () -> Unit,
) {
    val allRanked = remember(muscleSets, sortOrder, useLandmarks, target) {
        VolumeLandmarks.sortMuscles(muscleSets, sortOrder, useLandmarks, target)
    }
    val zoneCounts = remember(allRanked, useLandmarks) {
        if (useLandmarks) {
            allRanked.groupingBy { (m, sets) -> VolumeLandmarks.zoneFor(sets, VolumeLandmarks.of(m)) }.eachCount()
        } else emptyMap()
    }
    val shown = if (expanded) allRanked else allRanked.filter { it.second > 0.0 }.take(8).ifEmpty { allRanked.take(8) }
    val max = (allRanked.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0)
    val extra = MaterialTheme.extra
    val sortLabel = when (sortOrder) {
        VolumeSortOrder.SETS -> null
        VolumeSortOrder.GROUP -> "by group"
        VolumeSortOrder.ZONE -> if (useLandmarks) "by zone" else "by status"
    }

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
                        when {
                            useLandmarks && expanded -> "All ${Muscle.entries.size} muscle groups · MEV / MAV / MRV" + (sortLabel?.let { " · $it" } ?: "")
                            useLandmarks -> "Weekly volume vs MEV / MAV / MRV (tap for all ${Muscle.entries.size})" + (sortLabel?.let { " · $it" } ?: "")
                            expanded -> "All ${Muscle.entries.size} muscle groups (${sortLabel ?: "most to least worked"})"
                            else -> "Top worked muscles (tap to see all ${Muscle.entries.size} & weak spots)" + (sortLabel?.let { " · $it" } ?: "")
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (useLandmarks) {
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
                    } else if (expanded) {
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

            shown.forEach { (m, setsValue) ->
                if (useLandmarks) {
                    val lm = VolumeLandmarks.of(m)
                    val zone = VolumeLandmarks.zoneFor(setsValue, lm)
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
                                color = if (setsValue <= 0.0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            )
                            val groupPrefix = if (sortOrder == VolumeSortOrder.GROUP) "${m.group.label} · " else ""
                            Text(
                                if (expanded) "$groupPrefix${zone.label} · ${lm.mev}/${lm.mavLow}–${lm.mavHigh}/${lm.mrv}" else "$groupPrefix${zone.label}",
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
                            val mavStartFrac = (lm.mavLow / scaleMax).coerceIn(0f, 1f)
                            val mavEndFrac = (lm.mavHigh / scaleMax).coerceIn(mavStartFrac, 1f)
                            Box(
                                Modifier
                                    .offset(x = trackW * mavStartFrac)
                                    .width(trackW * (mavEndFrac - mavStartFrac))
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                            )
                            if (setsValue > 0.0) {
                                val fillFrac = (setsValue.toFloat() / scaleMax).coerceIn(0.03f, 1f)
                                Box(
                                    Modifier
                                        .fillMaxHeight()
                                        .width(trackW * fillFrac)
                                        .background(zoneColor, RoundedCornerShape(6.dp)),
                                )
                            }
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
                            if (isWeeklyAverage) "${formatWeight(setsValue)}/w" else formatWeight(setsValue),
                            Modifier.weight(0.18f),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (setsValue <= 0.0) MaterialTheme.colorScheme.onSurfaceVariant else zoneColor,
                            textAlign = TextAlign.End,
                        )
                    }
                } else {
                    val ratio = (setsValue / target).coerceIn(0.0, 1.0).toFloat()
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
                                fontWeight = if (setsValue < target * 0.35 && expanded) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (setsValue <= 0.0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            )
                            if (expanded || sortOrder == VolumeSortOrder.GROUP) {
                                Text(
                                    if (setsValue <= 0.0) "${m.group.label} · unworked"
                                    else if (setsValue < target * 0.4) "${m.group.label} · needs work"
                                    else m.group.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (setsValue < target * 0.4) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Box(Modifier.weight(0.47f).height(10.dp).background(extra.muscleIdle.copy(alpha = 0.35f), RoundedCornerShape(5.dp))) {
                            if (setsValue > 0.0) {
                                Box(
                                    Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth((setsValue / max).toFloat().coerceIn(0.04f, 1f))
                                        .background(barColor, RoundedCornerShape(5.dp)),
                                )
                            }
                        }
                        Text(
                            formatWeight(setsValue),
                            Modifier.weight(0.15f),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (setsValue <= 0.0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.End,
                        )
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (useLandmarks) {
                        Text(
                            "Bar markers: white tick = MEV, shaded band = MAV target range, red tick = MRV.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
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

