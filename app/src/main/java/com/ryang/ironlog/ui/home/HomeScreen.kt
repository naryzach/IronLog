package com.ryang.ironlog.ui.home

import com.ryang.ironlog.data.displayName
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.ryang.ironlog.AppContainer
import com.ryang.ironlog.data.SetType
import com.ryang.ironlog.data.db.WorkoutEntity
import com.ryang.ironlog.data.db.WorkoutFull
import com.ryang.ironlog.data.settings.AppSettings
import com.ryang.ironlog.domain.Analytics
import com.ryang.ironlog.domain.Overview
import com.ryang.ironlog.ui.components.AppCard
import com.ryang.ironlog.ui.components.ConfirmDialog
import com.ryang.ironlog.ui.components.Fmt
import com.ryang.ironlog.ui.components.SectionTitle
import com.ryang.ironlog.ui.components.StatTile
import com.ryang.ironlog.ui.components.appViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

data class RoutineSummary(val id: String, val name: String, val exerciseNames: List<String>, val totalSets: Int)

/** The routine to suggest next, and when it was last done (null = never). */
data class NextUp(val routine: RoutineSummary, val lastDone: LocalDate?)

data class DayDot(val date: LocalDate, val trained: Boolean, val isToday: Boolean)

class HomeViewModel(private val c: AppContainer) : ViewModel() {
    private val zone: ZoneId = ZoneId.systemDefault()

    val settings: StateFlow<AppSettings> = c.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val active: StateFlow<WorkoutEntity?> = c.workouts.activeWorkout.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val routines: StateFlow<List<RoutineSummary>> = combine(c.routines.routines, c.exercises.exercises) { routines, exercises ->
        val byId = exercises.associateBy { it.id }
        routines.map { r ->
            RoutineSummary(
                r.routine.id, r.routine.name,
                r.orderedItems.map { byId[it.exerciseId]?.displayName ?: "Unknown exercise" },
                r.items.sumOf { it.targetSets },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Whichever routine you haven't done for longest (never-done routines first), judged by routine id or matching workout name. */
    val nextUp: StateFlow<NextUp?> = combine(routines, c.workouts.finishedWorkouts) { rs, finished ->
        rs.filter { it.exerciseNames.isNotEmpty() }.map { r ->
            val last = finished.filter { it.workout.routineId == r.id || it.workout.name.equals(r.name, ignoreCase = true) }
                .maxOfOrNull { it.workout.startedAt }
            r to last
        }.minWithOrNull(compareBy({ it.second ?: Long.MIN_VALUE }, { it.first.name.lowercase() }))
            ?.let { (r, last) -> NextUp(r, last?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val weekDays: StateFlow<List<DayDot>> = c.workouts.finishedWorkouts.map { list ->
        val today = LocalDate.now(zone)
        val start = today.with(TemporalAdjusters.previousOrSame(WeekFields.of(Locale.getDefault()).firstDayOfWeek))
        val trained = list.map { Instant.ofEpochMilli(it.workout.startedAt).atZone(zone).toLocalDate() }.toSet()
        (0..6).map { i -> start.plusDays(i.toLong()).let { d -> DayDot(d, d in trained, d == today) } }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val recent: StateFlow<List<WorkoutFull>> =
        c.workouts.finishedWorkouts.map { it.take(3) }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val overview: StateFlow<Overview?> = c.workouts.setRecords
        .map { Analytics.overview(it, System.currentTimeMillis(), firstDay = WeekFields.of(Locale.getDefault()).firstDayOfWeek) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun startEmpty(onStarted: (String) -> Unit) = viewModelScope.launch { onStarted(c.workouts.startEmpty()) }
    fun startRoutine(id: String, onStarted: (String) -> Unit) = viewModelScope.launch { onStarted(c.workouts.startFromRoutine(id)) }
    fun deleteRoutine(id: String) = viewModelScope.launch { c.routines.delete(id) }
    fun duplicateRoutine(id: String) = viewModelScope.launch { c.routines.duplicate(id) }
}

private fun greeting(): String = LocalTime.now().hour.let { if (it < 12) "Good morning" else if (it < 18) "Good afternoon" else "Good evening" }

private fun agoText(date: LocalDate?): String {
    if (date == null) return "Not done yet"
    return when (val d = ChronoUnit.DAYS.between(date, LocalDate.now())) {
        0L -> "Done today"
        1L -> "Last done yesterday"
        else -> "Last done $d days ago"
    }
}

@Composable
fun HomeScreen(
    onOpenWorkout: (String) -> Unit,
    onEditRoutine: (String?) -> Unit,
) {
    val vm = appViewModel { HomeViewModel(it) }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val active by vm.active.collectAsStateWithLifecycle()
    val routines by vm.routines.collectAsStateWithLifecycle()
    val nextUp by vm.nextUp.collectAsStateWithLifecycle()
    val week by vm.weekDays.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val overview by vm.overview.collectAsStateWithLifecycle()
    var deleting by remember { mutableStateOf<RoutineSummary?>(null) }
    var chooser by remember { mutableStateOf(false) }
    val o = overview
    val thisWeek = o?.weeks?.lastOrNull()

    LazyColumn(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text(greeting(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    DateTimeFormatter.ofPattern("EEEE, MMMM d").format(LocalDate.now()),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            val a = active
            val n = nextUp
            when {
                a != null -> {
                    val now by produceState(System.currentTimeMillis()) { while (true) { value = System.currentTimeMillis(); delay(1000) } }
                    AppCard(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth().clickable { onOpenWorkout(a.id) },
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("In progress", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(a.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(Fmt.duration(now - a.startedAt), color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Button(onClick = { onOpenWorkout(a.id) }) { Text("Resume") }
                        }
                    }
                }
                n != null -> AppCard(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Next up", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        Text(n.routine.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            n.routine.exerciseNames.take(4).joinToString(", ") + if (n.routine.exerciseNames.size > 4) " +${n.routine.exerciseNames.size - 4}" else "",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${agoText(n.lastDone)} · ${Fmt.count(n.routine.totalSets, "set")}",
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = { vm.startRoutine(n.routine.id, onOpenWorkout) },
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(48.dp),
                        ) { Icon(Icons.Filled.PlayArrow, null); Text("Start workout", Modifier.padding(start = 6.dp)) }
                        TextButton({ chooser = true }, Modifier.align(Alignment.CenterHorizontally)) { Text("Choose something else") }
                    }
                }
                else -> AppCard(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Ready when you are", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "Start a blank workout, or build a routine (like Push day) and it will show up here as your next workout.",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button({ vm.startEmpty(onOpenWorkout) }, Modifier.fillMaxWidth().height(48.dp)) { Icon(Icons.Filled.Add, null); Text("Empty workout", Modifier.padding(start = 6.dp)) }
                        OutlinedButton({ onEditRoutine(null) }, Modifier.fillMaxWidth()) { Text("Create a routine") }
                    }
                }
            }
        }

        item {
            AppCard(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { week.forEach { DayCircle(it) } }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.LocalFireDepartment, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            "${Fmt.count(thisWeek?.workouts ?: 0, "workout")} this week" + ((o?.currentStreakWeeks ?: 0).takeIf { it > 1 }?.let { " · $it week streak" } ?: ""),
                            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Volume this week", Fmt.volume(thisWeek?.volumeKg ?: 0.0, settings.unit), Modifier.weight(1f))
                StatTile("Sets this week", "${thisWeek?.sets ?: 0}", Modifier.weight(1f))
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Routines", Modifier.weight(1f))
                TextButton({ onEditRoutine(null) }) { Icon(Icons.Filled.Add, null); Text("New", Modifier.padding(start = 4.dp)) }
            }
        }
        if (routines.isEmpty()) {
            item { Text("No routines yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        routines.forEach { r ->
            item(key = r.id) {
                RoutineCard(
                    r,
                    onStart = { vm.startRoutine(r.id, onOpenWorkout) },
                    onEdit = { onEditRoutine(r.id) },
                    onDuplicate = { vm.duplicateRoutine(r.id) },
                    onDelete = { deleting = r },
                )
            }
        }

        if (recent.isNotEmpty()) {
            item { SectionTitle("Recent") }
            recent.forEach { w -> item(key = "recent-${w.workout.id}") { RecentWorkoutRow(w, settings) { onOpenWorkout(w.workout.id) } } }
        }
    }

    deleting?.let { r ->
        ConfirmDialog("Delete \"${r.name}\"?", "Your logged workouts are not affected.", "Delete", { vm.deleteRoutine(r.id) }, { deleting = null }, destructive = true)
    }
    if (chooser) StartSheet(onDismiss = { chooser = false }, onOpenWorkout = onOpenWorkout, onNewRoutine = { onEditRoutine(null) })
}

@Composable
private fun DayCircle(d: DayDot) {
    val accent = MaterialTheme.colorScheme.primary
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            Modifier.size(34.dp).clip(CircleShape)
                .then(if (d.trained) Modifier.background(accent) else Modifier.border(BorderStroke(if (d.isToday) 2.dp else 1.dp, if (d.isToday) accent else MaterialTheme.colorScheme.outlineVariant), CircleShape)),
            contentAlignment = Alignment.Center,
        ) {
            if (d.trained) Icon(Icons.Filled.Check, "Trained", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onPrimary)
            else Text("${d.date.dayOfMonth}", style = MaterialTheme.typography.labelMedium, color = if (d.isToday) accent else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            d.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(2),
            style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center,
            color = if (d.isToday) accent else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = if (d.isToday) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@Composable
private fun RoutineCard(r: RoutineSummary, onStart: () -> Unit, onEdit: () -> Unit, onDuplicate: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    AppCard(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable(onClick = onEdit)) {
                Text(r.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "${Fmt.count(r.exerciseNames.size, "exercise")} · ${Fmt.count(r.totalSets, "set")}",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(onStart, enabled = r.exerciseNames.isNotEmpty(), contentPadding = PaddingValues(horizontal = 14.dp)) { Text("Start") }
            Box {
                IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, "Routine options") }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(text = { Text("Edit") }, onClick = { menu = false; onEdit() })
                    DropdownMenuItem(text = { Text("Duplicate") }, onClick = { menu = false; onDuplicate() })
                    DropdownMenuItem(text = { Text("Delete", color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; onDelete() })
                }
            }
        }
    }
}

@Composable
fun RecentWorkoutRow(w: WorkoutFull, settings: AppSettings, onClick: () -> Unit) {
    val sets = w.entries.flatMap { it.sets }.filter { it.completed }
    val volume = sets.filter { it.type != SetType.WARMUP }.sumOf { it.weightKg * it.reps }
    AppCard(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(w.workout.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${Fmt.count(sets.size, "set")} · ${Fmt.volume(volume, settings.unit)}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(Fmt.relativeDay(w.workout.startedAt), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
