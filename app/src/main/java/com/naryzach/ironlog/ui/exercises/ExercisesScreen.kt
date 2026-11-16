package com.naryzach.ironlog.ui.exercises

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.ui.body.MuscleMap
import com.naryzach.ironlog.ui.components.AppCard
import com.naryzach.ironlog.ui.components.CenteredProgress
import com.naryzach.ironlog.ui.components.ConfirmDialog
import com.naryzach.ironlog.ui.components.ExerciseDemo
import com.naryzach.ironlog.ui.components.container
import com.naryzach.ironlog.ui.stats.ExerciseHistoryList
import com.naryzach.ironlog.ui.theme.extra
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisesScreen(onBack: () -> Unit, onOpen: (String) -> Unit, onCreate: () -> Unit) {
    val c = container()
    val exercises by c.exercises.exercises.collectAsState(initial = emptyList())
    val workoutCounts by c.workouts.exerciseWorkoutCounts.collectAsState(initial = emptyMap())
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Exercises") },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = onCreate, icon = { Icon(Icons.Filled.Add, null) }, text = { Text("New exercise") })
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            ExerciseBrowser(exercises = exercises, workoutCounts = workoutCounts, onClick = { onOpen(it.id) })
        }
    }
}

private val detailTabs = listOf("Demo", "Muscles", "History")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseDetailScreen(
    exerciseId: String,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onAddedToWorkout: (workoutId: String) -> Unit,
    onOpenSessions: (exerciseId: String) -> Unit = {},
    onOpenWorkout: (workoutId: String) -> Unit = {},
) {
    val c = container()
    val exercise by c.exercises.observe(exerciseId).collectAsStateWithLifecycle(initialValue = null)
    val active by c.workouts.activeWorkout.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    // opens on the tab you used last, whichever exercise that was; a tap here changes it for the next one
    val savedTab by c.settings.settings.map { it.exerciseTab }.collectAsStateWithLifecycle(initialValue = null)
    var pickedTab by rememberSaveable(exerciseId) { mutableStateOf<Int?>(null) }
    val tab = pickedTab ?: savedTab

    val ex = exercise
    if (ex == null || tab == null) { CenteredProgress(); return }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { ExerciseTitleBlock(ex) },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton({ scope.launch { c.exercises.setFavorite(ex.id, !ex.isFavorite) } }) {
                        Icon(if (ex.isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder, "Favourite", tint = if (ex.isFavorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton({ onEdit(ex.id) }) { Icon(Icons.Filled.Edit, "Edit") }
                    Box {
                        IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                        DropdownMenu(menu, { menu = false }) {
                            if (ex.isArchived) DropdownMenuItem(
                                text = { Text("Restore exercise") },
                                leadingIcon = { Icon(Icons.Filled.Restore, null) },
                                onClick = { menu = false; scope.launch { c.exercises.restore(ex.id) } },
                            )
                            else DropdownMenuItem(
                                text = { Text(if (ex.isBuiltIn) "Hide exercise" else "Delete exercise") },
                                leadingIcon = { Icon(Icons.Filled.Delete, null) },
                                onClick = { menu = false; confirmDelete = true },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            PrimaryTabRow(selectedTabIndex = tab) {
                detailTabs.forEachIndexed { i, title -> Tab(selected = tab == i, onClick = { pickedTab = i; scope.launch { c.settings.setExerciseTab(i) } }, text = { Text(title) }) }
            }
            when (tab) {
                0 -> DemoTab(ex, startLabel = if (active != null) "Add to current workout" else "Start a workout with this") {
                    scope.launch {
                        val workoutId = c.workouts.startEmpty()
                        c.workouts.addExercise(workoutId, ex.id)
                        onAddedToWorkout(workoutId)
                    }
                }
                1 -> MusclesTab(ex)
                else -> ExerciseHistoryList(
                    ex,
                    Modifier.fillMaxWidth(),
                    onOpenSessions = { onOpenSessions(ex.id) },
                    onOpenWorkout = onOpenWorkout,
                )
            }
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = if (ex.isBuiltIn) "Hide ${ex.name}?" else "Delete ${ex.name}?",
            message = if (ex.isBuiltIn) "It will be hidden from lists. Your history keeps it and you can restore it any time from the Archived filter."
            else "If you've logged this exercise it will be archived instead so your history stays intact.",
            confirmLabel = if (ex.isBuiltIn) "Hide" else "Delete",
            destructive = true,
            onConfirm = { scope.launch { c.exercises.deleteOrArchive(ex.id); onBack() } },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun DemoTab(ex: ExerciseEntity, startLabel: String, onStart: () -> Unit) {
    LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { ExerciseDemo(ex, Modifier.fillMaxWidth()) }
        if (ex.instructions.isNotBlank()) item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("How to do it", style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                ex.instructions.lines().filter { it.isNotBlank() }.forEachIndexed { i, step ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            Modifier.size(24.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) { Text("${i + 1}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer) }
                        Text(step, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        if (ex.tips.isNotBlank()) item {
            AppCard(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), shape = RoundedCornerShape(16.dp)) {
                Text(ex.tips, Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        }
        if (!ex.isArchived) item {
            Button(onClick = onStart, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text(startLabel) }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun MusclesTab(ex: ExerciseEntity) {
    val isStretch = ex.id == "stretching" || ex.name.contains("stretch", ignoreCase = true) || com.naryzach.ironlog.ui.figure.FigureAnimations.isStretchAnimation(ex.animationKey)
    LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        item {
            AppCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
                Column(Modifier.padding(16.dp)) {
                    MuscleMap(Modifier.fillMaxWidth(0.9f).align(Alignment.CenterHorizontally), if (isStretch) emptySet() else ex.primaryMuscles.toSet(), if (isStretch) emptySet() else ex.secondaryMuscles.toSet())
                    Spacer(Modifier.height(8.dp))
                    MuscleLegend(ex, isStretch)
                }
            }
        }
    }
}

@Composable
private fun MuscleLegend(ex: ExerciseEntity, isStretch: Boolean = false) {
    val extra = MaterialTheme.extra
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (isStretch) {
            Text("Stretching & mobility exercise · no target muscles recorded.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return
        }
        if (ex.primaryMuscles.isNotEmpty()) LegendLine(extra.muscleHot, "Primary", ex.primaryMuscles.joinToString(", ") { it.label })
        if (ex.secondaryMuscles.isNotEmpty()) LegendLine(extra.muscleWarm, "Secondary", ex.secondaryMuscles.joinToString(", ") { it.label })
        if (ex.primaryMuscles.isEmpty() && ex.secondaryMuscles.isEmpty()) {
            Text("No muscles selected - edit the exercise to set them.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LegendLine(color: Color, title: String, text: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.padding(top = 4.dp).size(12.dp).background(color, CircleShape))
        Text("$title: $text", style = MaterialTheme.typography.bodyMedium)
    }
}
