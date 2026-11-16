package com.naryzach.ironlog.ui.exercises

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.naryzach.ironlog.ui.components.container

/** How many recently used exercises the picker lists at the top. */
private const val RECENT_SHOWN = 10

/**
 * Exercise picker used by workouts and routines, as a full-height bottom sheet (the sheet handles system-bar
 * insets, which a raw Dialog window does not on Android 15).
 *
 * Tap an exercise and it is added straight away. Press and hold one to start picking several: check boxes appear,
 * and with [allowSuperset] two or more are added as a superset. [onPicked] gets the ids in the order they were
 * picked and whether they form a superset.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisePickerDialog(
    onPicked: (ids: List<String>, superset: Boolean) -> Unit,
    onCreateNew: () -> Unit,
    onDismiss: () -> Unit,
    allowSuperset: Boolean = true,
    title: String = "Add exercise",
    singleSelect: Boolean = false,
    /** Exercises already in the workout or routine being edited: they are left out of "Recent" (still in the full list). */
    alreadyAdded: Set<String> = emptySet(),
) {
    val c = container()
    val exercises by c.exercises.exercises.collectAsState(initial = emptyList())
    val recentIds by c.workouts.recentExerciseIds.collectAsState(initial = emptyList())
    val workoutCounts by c.workouts.exerciseWorkoutCounts.collectAsState(initial = emptyMap())
    val recentExercises = remember(recentIds, exercises, alreadyAdded) {
        val exerciseMap = exercises.associateBy { it.id }
        recentIds.filter { it !in alreadyAdded }.mapNotNull { exerciseMap[it] }.take(RECENT_SHOWN)
    }
    var selected by remember { mutableStateOf(listOf<String>()) }
    val selecting = !singleSelect && selected.isNotEmpty()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxHeight(0.96f)) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    if (selecting) "${selected.size} selected" else title,
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                )
                if (selecting) {
                    IconButton({ selected = emptyList() }) { Icon(Icons.Filled.Close, "Cancel selection") }
                } else {
                    TextButton(onClick = onCreateNew) { Icon(Icons.Filled.Add, null); Text("New exercise", Modifier.padding(start = 4.dp)) }
                }
            }
            Text(
                when {
                    singleSelect -> "Tap an exercise to swap it in (your existing sets are kept)"
                    selecting && allowSuperset -> "Tap to select more · two or more become a superset"
                    selecting -> "Tap to select more"
                    allowSuperset -> "Tap to add · hold to pick several as a superset"
                    else -> "Tap to add · hold to pick several"
                },
                Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ExerciseBrowser(
                exercises = exercises,
                recentExercises = recentExercises,
                workoutCounts = workoutCounts,
                modifier = Modifier.weight(1f),
                selected = if (selecting) selected.toSet() else null,
                onClick = { ex ->
                    if (selecting) selected = if (ex.id in selected) selected - ex.id else selected + ex.id
                    else { onPicked(listOf(ex.id), false); onDismiss() }
                },
                onLongClick = { ex -> if (!singleSelect && !selecting) selected = listOf(ex.id) },
                contentPadding = PaddingValues(bottom = 8.dp),
            )
            if (selecting) Button(
                onClick = { onPicked(selected, allowSuperset && selected.size > 1); onDismiss() },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(
                    when {
                        selected.size == 1 -> "Add exercise"
                        allowSuperset -> "Add ${selected.size} as a superset"
                        else -> "Add ${selected.size} exercises"
                    },
                )
            }
        }
    }
}
