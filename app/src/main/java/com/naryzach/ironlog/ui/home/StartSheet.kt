package com.naryzach.ironlog.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.naryzach.ironlog.data.db.RoutineFull
import com.naryzach.ironlog.ui.components.ConfirmDialog
import com.naryzach.ironlog.ui.components.container
import com.naryzach.ironlog.ui.stats.WeakSpotRoutineDialog
import kotlinx.coroutines.launch

/**
 * Where a workout is started from (the raised center button, or "Choose something else" on Today): an empty workout,
 * a smart weak-spot workout, one of your routines, or a new routine. This is also where routines are managed - edit, duplicate or delete them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartSheet(onDismiss: () -> Unit, onOpenWorkout: (String) -> Unit, onNewRoutine: () -> Unit, onEditRoutine: (String) -> Unit) {
    val c = container()
    val routines by c.routines.routines.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var deleting by remember { mutableStateOf<RoutineFull?>(null) }
    var showWeakSpotDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Text("Start a workout", Modifier.padding(horizontal = 20.dp, vertical = 4.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            SheetRow(Icons.Filled.Add, "Empty workout", "Add exercises as you go") {
                scope.launch { val id = c.workouts.startEmpty(); onDismiss(); onOpenWorkout(id) }
            }
            SheetRow(Icons.Filled.AutoAwesome, "Smart weak-spot workout", "Build a routine targeting your least-worked muscles") {
                showWeakSpotDialog = true
            }
            if (routines.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Text("Your routines", Modifier.padding(horizontal = 20.dp, vertical = 4.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                routines.forEach { r ->
                    SheetRow(
                        Icons.Filled.PlayArrow, r.routine.name,
                        "${r.items.size} exercise${if (r.items.size == 1) "" else "s"} · ${r.items.sumOf { it.totalSets }} sets",
                        enabled = r.items.isNotEmpty(),
                        trailing = {
                            var menu by remember { mutableStateOf(false) }
                            Box {
                                IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, "Routine options") }
                                DropdownMenu(menu, { menu = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Edit") },
                                        leadingIcon = { Icon(Icons.Filled.Edit, null) },
                                        onClick = { menu = false; onDismiss(); onEditRoutine(r.routine.id) },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Duplicate") },
                                        leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                                        onClick = { menu = false; scope.launch { c.routines.duplicate(r.routine.id) } },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                        onClick = { menu = false; deleting = r },
                                    )
                                }
                            }
                        },
                    ) { scope.launch { val id = c.workouts.startFromRoutine(r.routine.id); onDismiss(); onOpenWorkout(id) } }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
            SheetRow(Icons.Filled.Add, "New routine", "Plan a workout to repeat") { onDismiss(); onNewRoutine() }
        }
    }

    if (showWeakSpotDialog) {
        WeakSpotRoutineDialog(
            days = 30,
            onDismiss = { showWeakSpotDialog = false },
            onEditRoutine = { id ->
                showWeakSpotDialog = false
                onDismiss()
                onEditRoutine(id)
            },
            onOpenWorkout = { id ->
                showWeakSpotDialog = false
                onDismiss()
                onOpenWorkout(id)
            },
        )
    }

    deleting?.let { r ->
        ConfirmDialog(
            "Delete \"${r.routine.name}\"?", "Your logged workouts are not affected.", "Delete",
            { scope.launch { c.routines.delete(r.routine.id) } }, { deleting = null }, destructive = true,
        )
    }
}

@Composable
private fun SheetRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(start = 20.dp, end = if (trailing != null) 4.dp else 20.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, null, tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(title, fontWeight = FontWeight.Medium, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing?.invoke()
    }
}
