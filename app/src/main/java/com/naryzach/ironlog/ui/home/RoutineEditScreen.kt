package com.naryzach.ironlog.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.naryzach.ironlog.AppContainer
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.displayName
import com.naryzach.ironlog.data.formatWeight
import com.naryzach.ironlog.data.repo.RoutineDraftItem
import com.naryzach.ironlog.data.repo.toDetailed
import com.naryzach.ironlog.data.repo.toSimple
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.domain.PlannedSet
import com.naryzach.ironlog.ui.components.AppCard
import com.naryzach.ironlog.ui.components.CenteredProgress
import com.naryzach.ironlog.ui.components.appViewModel
import com.naryzach.ironlog.ui.components.container
import com.naryzach.ironlog.ui.exercises.ExercisePickerDialog
import com.naryzach.ironlog.ui.workout.CompactField
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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
                items = r.orderedItems.map { RoutineDraftItem.from(it) }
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

    /** Puts every exercise of the routine into detailed (every set spelled out) or simple (sets and reps) mode. */
    fun setAllDetailed(detailed: Boolean) { items = items.map { if (detailed) it.toDetailed() else it.toSimple() } }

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
    val settings by container().settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    var picker by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    if (vm.loading) { CenteredProgress(); return }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (routineId == null) "New routine" else "Edit routine") },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    TextButton({ vm.save { onBack() } }, enabled = vm.name.isNotBlank() && vm.items.isNotEmpty() && !vm.saving) { Text("Save") }
                    Box {
                        IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                        DropdownMenu(menu, { menu = false }) {
                            DropdownMenuItem(text = { Text("Every exercise: detailed") }, onClick = { menu = false; vm.setAllDetailed(true) })
                            DropdownMenuItem(text = { Text("Every exercise: simple") }, onClick = { menu = false; vm.setAllDetailed(false) })
                        }
                    }
                },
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
                    name = exercises[item.exerciseId]?.displayName ?: "Unknown exercise", item = item, unit = settings.unit,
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
    unit: WeightUnit,
    canUp: Boolean,
    canDown: Boolean,
    onChange: (RoutineDraftItem) -> Unit,
    onRemove: () -> Unit,
    onMove: (Int) -> Unit,
) {
    val detailed = item.plan != null
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    AppCard(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                IconButton({ onMove(-1) }, enabled = canUp) { Icon(Icons.Filled.ExpandLess, "Move up") }
                IconButton({ onMove(1) }, enabled = canDown) { Icon(Icons.Filled.ExpandMore, "Move down") }
                IconButton(onRemove) { Icon(Icons.Filled.Delete, "Remove", tint = MaterialTheme.colorScheme.error) }
            }

            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(!detailed, { onChange(item.toSimple()) }, SegmentedButtonDefaults.itemShape(0, 2)) { Text("Simple") }
                SegmentedButton(detailed, { onChange(item.toDetailed()) }, SegmentedButtonDefaults.itemShape(1, 2)) { Text("Detailed") }
            }
            Text(
                if (detailed) "Every set spelled out. Leave a weight or reps empty to use what you did last time."
                else "Just sets and reps. Warm-up sets, drop sets and failure sets are copied from your last session.",
                style = MaterialTheme.typography.bodySmall, color = muted,
            )

            if (item.plan != null) {
                DetailedSets(item.plan, unit) { onChange(item.copy(plan = it)) }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Sets", Modifier.width(52.dp), color = muted)
                    IconButton({ onChange(item.copy(targetSets = (item.targetSets - 1).coerceAtLeast(1))) }) { Icon(Icons.Filled.Remove, "Fewer sets") }
                    Text("${item.targetSets}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    IconButton({ onChange(item.copy(targetSets = (item.targetSets + 1).coerceAtMost(20))) }) { Icon(Icons.Filled.Add, "More sets") }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Reps", Modifier.width(52.dp), color = muted)
                    var min by remember(item.exerciseId, item.repsMin) { mutableStateOf(item.repsMin.toString()) }
                    var max by remember(item.exerciseId, item.repsMax) { mutableStateOf(item.repsMax.toString()) }
                    CompactField(min, { v ->
                        min = v.filter { it.isDigit() }.take(3)
                        min.toIntOrNull()?.let { onChange(item.copy(repsMin = it.coerceAtLeast(1), repsMax = maxOf(item.repsMax, it))) }
                    }, Modifier.width(72.dp))
                    Text("to")
                    CompactField(max, { v ->
                        max = v.filter { it.isDigit() }.take(3)
                        max.toIntOrNull()?.let { onChange(item.copy(repsMax = it.coerceAtLeast(1), repsMin = minOf(item.repsMin, it))) }
                    }, Modifier.width(72.dp))
                }
            }

            // rest has a row of its own, so "auto" is never squeezed into two lines
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Rest", Modifier.width(52.dp), color = muted)
                var rest by remember(item.exerciseId) { mutableStateOf(item.restSeconds?.toString() ?: "") }
                CompactField(rest, { v ->
                    rest = v.filter { it.isDigit() }.take(4)
                    onChange(item.copy(restSeconds = rest.toIntOrNull()))
                }, Modifier.width(88.dp), placeholder = "auto", keyboardType = KeyboardType.Number)
                Text("seconds", color = muted)
            }
        }
    }
}

/** The sets of a detailed exercise: warm-ups, working sets, drop sets and failure sets, each with an optional weight and reps. */
@Composable
private fun DetailedSets(plan: List<PlannedSet>, unit: WeightUnit, onChange: (List<PlannedSet>) -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val label = MaterialTheme.typography.labelSmall
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("SET", Modifier.width(48.dp), style = label, color = muted, textAlign = TextAlign.Center)
            Text(unit.label.uppercase(), Modifier.weight(1f), style = label, color = muted, textAlign = TextAlign.Center)
            Text("REPS", Modifier.weight(1f), style = label, color = muted, textAlign = TextAlign.Center)
            Spacer(Modifier.width(40.dp))
        }
        var working = 0
        plan.forEachIndexed { i, set ->
            if (set.type != SetType.WARMUP) working++
            PlannedSetRow(
                index = i, number = working, set = set, unit = unit, planSize = plan.size,
                onChange = { updated -> onChange(plan.toMutableList().also { it[i] = updated }) },
                onDelete = { onChange(plan.toMutableList().also { it.removeAt(i) }) },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton({
                // a new warm-up goes after the warm-ups that are already there
                val at = plan.takeWhile { it.type == SetType.WARMUP }.size
                onChange(plan.toMutableList().also { it.add(at, PlannedSet(SetType.WARMUP)) })
            }) { Icon(Icons.Filled.Add, null, Modifier.size(18.dp)); Text("Warm-up", Modifier.padding(start = 4.dp)) }
            TextButton({
                val last = plan.lastOrNull { it.type != SetType.WARMUP }
                onChange(plan + PlannedSet(SetType.NORMAL, last?.weightKg, last?.reps))
            }) { Icon(Icons.Filled.Add, null, Modifier.size(18.dp)); Text("Set", Modifier.padding(start = 4.dp)) }
        }
    }
}

@Composable
private fun PlannedSetRow(
    index: Int,
    number: Int,
    set: PlannedSet,
    unit: WeightUnit,
    planSize: Int,
    onChange: (PlannedSet) -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    // typed text is kept locally so "8." or an emptied box isn't fought by the model; rows that come and go reset it
    var weight by remember(index, planSize, unit) { mutableStateOf(set.weightKg?.let { formatWeight(unit.fromKg(it)) } ?: "") }
    var reps by remember(index, planSize) { mutableStateOf(set.reps?.toString() ?: "") }
    val typeColor = when (set.type) {
        SetType.WARMUP -> MaterialTheme.colorScheme.tertiary
        SetType.DROP -> MaterialTheme.colorScheme.secondary
        SetType.FAILURE -> MaterialTheme.colorScheme.error
        SetType.NORMAL -> MaterialTheme.colorScheme.onSurface
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(48.dp)) {
            Box(
                Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(10.dp))
                    .then(Modifier.clickable { menu = true }),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (set.type == SetType.NORMAL) "$number" else set.type.short, fontWeight = FontWeight.Bold, color = typeColor)
            }
            DropdownMenu(menu, { menu = false }) {
                SetType.entries.forEach { t ->
                    DropdownMenuItem(
                        text = { Text(t.label) },
                        onClick = { menu = false; onChange(set.copy(type = t)) },
                        trailingIcon = if (t == set.type) ({ Icon(Icons.Filled.Check, null) }) else null,
                    )
                }
            }
        }
        CompactField(
            weight,
            { raw ->
                weight = raw.filter { it.isDigit() || it == '.' || it == ',' }
                val kg = weight.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }?.let { unit.toKg(it) }
                onChange(set.copy(weightKg = kg))
            },
            Modifier.weight(1f), placeholder = "last", keyboardType = KeyboardType.Decimal,
        )
        CompactField(
            reps,
            { raw ->
                reps = raw.filter { it.isDigit() }.take(3)
                onChange(set.copy(reps = reps.toIntOrNull()?.takeIf { it > 0 }))
            },
            Modifier.weight(1f), placeholder = "last", keyboardType = KeyboardType.Number,
        )
        IconButton(onDelete, Modifier.size(40.dp), enabled = planSize > 1) {
            Icon(Icons.Filled.Close, "Remove this set", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
