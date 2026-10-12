package com.ryang.ironlog.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.ryang.ironlog.AppContainer
import com.ryang.ironlog.data.db.ExerciseEntity
import com.ryang.ironlog.data.displayName
import com.ryang.ironlog.data.repo.RoutineDraftItem
import com.ryang.ironlog.ui.components.CenteredProgress
import com.ryang.ironlog.ui.components.appViewModel
import com.ryang.ironlog.ui.exercises.ExercisePickerDialog
import com.ryang.ironlog.ui.workout.CompactField
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.ryang.ironlog.ui.components.AppCard

class RoutineEditViewModel(private val c: AppContainer, private val routineId: String?) : ViewModel() {
    var name by mutableStateOf("")
    var items by mutableStateOf(listOf<RoutineDraftItem>())
    var loading by mutableStateOf(routineId != null)
    var saving by mutableStateOf(false)

    val exercises: StateFlow<Map<String, ExerciseEntity>> =
        c.exercises.exercises.map { l -> l.associateBy { it.id } }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private var notes = ""

    init {
        if (routineId != null) viewModelScope.launch {
            c.routines.get(routineId)?.let { r ->
                name = r.routine.name; notes = r.routine.notes
                items = r.orderedItems.map { RoutineDraftItem(it.exerciseId, it.targetSets, it.repsMin, it.repsMax, it.restSeconds, it.notes) }
            }
            loading = false
        }
    }

    fun addExercises(ids: List<String>) { items = items + ids.map { RoutineDraftItem(it) } }
    fun update(index: Int, item: RoutineDraftItem) { items = items.toMutableList().also { it[index] = item } }
    fun remove(index: Int) { items = items.toMutableList().also { it.removeAt(index) } }
    fun move(index: Int, delta: Int) {
        val to = (index + delta).coerceIn(0, items.lastIndex)
        if (to != index) items = items.toMutableList().also { it.add(to, it.removeAt(index)) }
    }

    fun save(onDone: (String) -> Unit) {
        if (saving) return
        saving = true
        viewModelScope.launch { onDone(c.routines.save(routineId, name, notes, items)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineEditScreen(routineId: String?, onBack: () -> Unit, onCreateExercise: () -> Unit) {
    val vm = appViewModel(key = "routine-${routineId ?: "new"}") { RoutineEditViewModel(it, routineId) }
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    var picker by remember { mutableStateOf(false) }
    if (vm.loading) { CenteredProgress(); return }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (routineId == null) "New routine" else "Edit routine") },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = { TextButton({ vm.save { onBack() } }, enabled = vm.name.isNotBlank() && vm.items.isNotEmpty() && !vm.saving) { Text("Save") } },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                OutlinedTextField(vm.name, { vm.name = it }, label = { Text("Routine name (e.g. Push day)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            itemsIndexed(vm.items) { index, item ->
                RoutineItemCard(
                    name = exercises[item.exerciseId]?.displayName ?: "Unknown exercise", item = item,
                    canUp = index > 0, canDown = index < vm.items.lastIndex,
                    onChange = { vm.update(index, it) }, onRemove = { vm.remove(index) }, onMove = { vm.move(index, it) },
                )
            }
            item {
                OutlinedButton({ picker = true }, Modifier.fillMaxWidth()) { Icon(Icons.Filled.Add, null); Text("Add exercise", Modifier.padding(start = 6.dp)) }
            }
        }
    }
    if (picker) ExercisePickerDialog(onPicked = { ids, _ -> vm.addExercises(ids) }, allowSuperset = false, onCreateNew = { picker = false; onCreateExercise() }, onDismiss = { picker = false })
}

@Composable
private fun RoutineItemCard(
    name: String,
    item: RoutineDraftItem,
    canUp: Boolean,
    canDown: Boolean,
    onChange: (RoutineDraftItem) -> Unit,
    onRemove: () -> Unit,
    onMove: (Int) -> Unit,
) {
    AppCard(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                IconButton({ onMove(-1) }, enabled = canUp) { Icon(Icons.Filled.ExpandLess, "Move up") }
                IconButton({ onMove(1) }, enabled = canDown) { Icon(Icons.Filled.ExpandMore, "Move down") }
                IconButton(onRemove) { Icon(Icons.Filled.Delete, "Remove", tint = MaterialTheme.colorScheme.error) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sets", Modifier.width(44.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                IconButton({ onChange(item.copy(targetSets = (item.targetSets - 1).coerceAtLeast(1))) }) { Icon(Icons.Filled.Remove, "Fewer sets") }
                Text("${item.targetSets}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                IconButton({ onChange(item.copy(targetSets = (item.targetSets + 1).coerceAtMost(20))) }) { Icon(Icons.Filled.Add, "More sets") }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Reps", Modifier.width(44.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                var min by remember(item.exerciseId, item.repsMin) { mutableStateOf(item.repsMin.toString()) }
                var max by remember(item.exerciseId, item.repsMax) { mutableStateOf(item.repsMax.toString()) }
                CompactField(min, { v ->
                    min = v.filter { it.isDigit() }.take(3)
                    min.toIntOrNull()?.let { onChange(item.copy(repsMin = it.coerceAtLeast(1), repsMax = maxOf(item.repsMax, it))) }
                }, Modifier.width(64.dp))
                Text("to")
                CompactField(max, { v ->
                    max = v.filter { it.isDigit() }.take(3)
                    max.toIntOrNull()?.let { onChange(item.copy(repsMax = it.coerceAtLeast(1), repsMin = minOf(item.repsMin, it))) }
                }, Modifier.width(64.dp))
                Text("   Rest", color = MaterialTheme.colorScheme.onSurfaceVariant)
                var rest by remember(item.exerciseId) { mutableStateOf(item.restSeconds?.toString() ?: "") }
                CompactField(rest, { v ->
                    rest = v.filter { it.isDigit() }.take(4)
                    onChange(item.copy(restSeconds = rest.toIntOrNull()))
                }, Modifier.width(64.dp), placeholder = "auto", keyboardType = KeyboardType.Number)
                Text("s", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
