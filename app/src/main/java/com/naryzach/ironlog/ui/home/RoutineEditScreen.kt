package com.naryzach.ironlog.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewHeadline
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.naryzach.ironlog.AppContainer
import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.displayName
import com.naryzach.ironlog.data.equipmentLabel
import com.naryzach.ironlog.data.formatWeight
import com.naryzach.ironlog.data.repo.RoutineDraftItem
import com.naryzach.ironlog.data.repo.toDetailed
import com.naryzach.ironlog.data.repo.toSimple
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.domain.OneRepMax
import com.naryzach.ironlog.domain.PercentBase
import com.naryzach.ironlog.domain.PlannedSet
import com.naryzach.ironlog.domain.RoutineSupersets
import com.naryzach.ironlog.domain.SupersetMark
import com.naryzach.ironlog.domain.SupersetMarks
import com.naryzach.ironlog.ui.theme.supersetColor
import com.naryzach.ironlog.ui.theme.supersetTint
import com.naryzach.ironlog.domain.SetStructure
import com.naryzach.ironlog.ui.components.AppCard
import com.naryzach.ironlog.ui.components.CenteredProgress
import com.naryzach.ironlog.ui.components.ExercisePercentRefs
import com.naryzach.ironlog.ui.components.SetPlanDetailedEditor
import com.naryzach.ironlog.ui.components.appViewModel
import com.naryzach.ironlog.ui.components.computeExercisePercentRefs
import com.naryzach.ironlog.ui.components.container
import com.naryzach.ironlog.ui.exercises.ExercisePickerDialog
import com.naryzach.ironlog.ui.workout.CompactField
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class RoutineEditViewModel(private val c: AppContainer, private val routineId: String?) : ViewModel() {
    var name by mutableStateOf("")
    var items by mutableStateOf(listOf<RoutineDraftItem>())
    var loading by mutableStateOf(routineId != null)
    var saving by mutableStateOf(false)

    val exercises: StateFlow<Map<String, ExerciseEntity>> =
        c.exercises.exercises.map { l -> l.associateBy { it.id } }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val percentRefsKg: StateFlow<Map<String, ExercisePercentRefs>> =
        combine(c.workouts.setRecords, c.settings.settings) { records, settings ->
            computeExercisePercentRefs(records, settings)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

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

    /** Adds exercises to the end; with [superset] (and two or more) they are one superset. */
    fun addExercises(ids: List<String>, superset: Boolean = false) {
        val group = if (superset && ids.size > 1) RoutineSupersets.newId() else null
        items = items + ids.map { RoutineDraftItem(it, supersetId = group) }
    }
    fun update(index: Int, item: RoutineDraftItem) { items = items.toMutableList().also { it[index] = item } }

    private fun withSupersets(ids: List<String?>) { items = items.mapIndexed { i, it -> it.copy(supersetId = ids[i]) } }
    /** Joins the exercise with the one below it into a superset (or adds that one to the superset it is already in). */
    fun joinWithNext(index: Int) = withSupersets(RoutineSupersets.joinWithNext(items.map { it.supersetId }, index))
    fun leaveSuperset(index: Int) = withSupersets(RoutineSupersets.leave(items.map { it.supersetId }, index))
    fun replaceExercise(index: Int, newExerciseId: String) {
        if (index in items.indices) {
            items = items.toMutableList().also { it[index] = it[index].copy(exerciseId = newExerciseId) }
        }
    }
    fun remove(index: Int) { items = items.toMutableList().also { it.removeAt(index) } }
    fun move(index: Int, delta: Int) {
        val to = (index + delta).coerceIn(0, items.lastIndex)
        if (to != index) items = items.toMutableList().also { it.add(to, it.removeAt(index)) }
    }
    fun reorder(orderedUids: List<String>) {
        val byUid = items.associateBy { it.uid }
        val seen = orderedUids.toSet()
        items = orderedUids.mapNotNull { byUid[it] } + items.filter { it.uid !in seen }
    }

    /** Puts every exercise of the routine into detailed (every set spelled out) or simple (sets and reps) mode. */
    fun setAllDetailed(detailed: Boolean) { items = items.map { if (detailed) it.toDetailed() else it.toSimple() } }

    fun setFallbackOneRmKg(exerciseId: String, kg: Double) {
        viewModelScope.launch { c.settings.setProgramOneRmKg(exerciseId, kg) }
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
    val percentRefsKg by vm.percentRefsKg.collectAsStateWithLifecycle()
    val settings by container().settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    var picker by remember { mutableStateOf(false) }
    var replacingIndex by remember { mutableStateOf<Int?>(null) }
    var menu by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current

    val lazyListState = rememberLazyListState()
    var viewportTopInRoot by remember { mutableFloatStateOf(0f) }
    var viewportBottomInRoot by remember { mutableFloatStateOf(0f) }
    var columnTopInRoot by remember { mutableFloatStateOf(0f) }

    var draggingUid by remember { mutableStateOf<String?>(null) }
    var currentFingerRootY by remember { mutableFloatStateOf(0f) }
    val collapsedHeights = remember { mutableStateMapOf<String, Int>() }
    val spacingPx = with(density) { 12.dp.toPx() }
    val defaultCollapsedHeightPx = with(density) { 64.dp.toPx() }
    val scrollEdgeThresholdPx = with(density) { 90.dp.toPx() }
    val maxScrollStepPx = with(density) { 14.dp.toPx() }

    fun slotTop(index: Int, uids: List<String>): Float {
        var top = columnTopInRoot
        for (i in 0 until index) {
            val h = collapsedHeights[uids[i]]?.toFloat() ?: defaultCollapsedHeightPx
            top += h + spacingPx
        }
        return top
    }

    fun slotCenter(index: Int, uids: List<String>): Float {
        val top = slotTop(index, uids)
        val curH = collapsedHeights[uids.getOrNull(index)]?.toFloat() ?: defaultCollapsedHeightPx
        return top + curH / 2f
    }

    fun checkAndSwap() {
        val activeUid = draggingUid ?: return
        val mutableUids = vm.items.map { it.uid }.toMutableList()
        var curIdx = mutableUids.indexOf(activeUid)
        if (curIdx < 0) return

        val fingerY = currentFingerRootY
        var swapped = false

        while (curIdx > 0 && fingerY < slotCenter(curIdx - 1, mutableUids)) {
            val tmp = mutableUids[curIdx - 1]
            mutableUids[curIdx - 1] = mutableUids[curIdx]
            mutableUids[curIdx] = tmp
            curIdx--
            swapped = true
        }
        while (curIdx >= 0 && curIdx < mutableUids.lastIndex && fingerY > slotCenter(curIdx + 1, mutableUids)) {
            val tmp = mutableUids[curIdx + 1]
            mutableUids[curIdx + 1] = mutableUids[curIdx]
            mutableUids[curIdx] = tmp
            curIdx++
            swapped = true
        }
        if (swapped) {
            vm.reorder(mutableUids)
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    LaunchedEffect(draggingUid) {
        if (draggingUid == null) return@LaunchedEffect
        while (isActive && draggingUid != null) {
            val fingerY = currentFingerRootY
            var scrollDelta = 0f
            if (viewportBottomInRoot > viewportTopInRoot && fingerY > 0f) {
                val topThreshold = viewportTopInRoot + scrollEdgeThresholdPx
                val bottomThreshold = viewportBottomInRoot - scrollEdgeThresholdPx
                if (fingerY < topThreshold) {
                    val ratio = ((topThreshold - fingerY) / scrollEdgeThresholdPx).coerceIn(0.15f, 1.8f)
                    scrollDelta = -maxScrollStepPx * ratio
                } else if (fingerY > bottomThreshold) {
                    val ratio = ((fingerY - bottomThreshold) / scrollEdgeThresholdPx).coerceIn(0.15f, 1.8f)
                    scrollDelta = maxScrollStepPx * ratio
                }
            }
            if (scrollDelta != 0f) {
                val consumed = lazyListState.scrollBy(scrollDelta)
                if (consumed != 0f) {
                    columnTopInRoot -= consumed
                    checkAndSwap()
                }
            }
            delay(16)
        }
    }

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
                            DropdownMenuItem(
                                text = { Text("Every exercise: detailed") },
                                leadingIcon = { Icon(Icons.Filled.Tune, null) },
                                onClick = { menu = false; vm.setAllDetailed(true) },
                            )
                            DropdownMenuItem(
                                text = { Text("Every exercise: simple") },
                                leadingIcon = { Icon(Icons.Filled.ViewHeadline, null) },
                                onClick = { menu = false; vm.setAllDetailed(false) },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            state = lazyListState,
            modifier = Modifier
                .padding(padding)
                .imePadding()
                .onGloballyPositioned { coords ->
                    val pos = coords.positionInRoot()
                    viewportTopInRoot = pos.y
                    viewportBottomInRoot = pos.y + coords.size.height
                },
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                OutlinedTextField(vm.name, { vm.name = it }, label = { Text("Routine name (e.g. Push day)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            item(key = "routine-items-column") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            columnTopInRoot = coords.positionInRoot().y
                        },
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (draggingUid != null) {
                        Text(
                            "Reordering routine Â· drag up or down and release",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                    val currentUids = vm.items.map { it.uid }
                    val marks = SupersetMarks.of(vm.items.map { it.supersetId })
                    vm.items.forEachIndexed { index, item ->
                        key(item.uid) {
                            val ex = exercises[item.exerciseId]
                            val isReordering = draggingUid != null
                            val isBeingDragged = draggingUid == item.uid
                            val dragTranslationY = if (isBeingDragged && currentUids.isNotEmpty()) {
                                val curIdx = currentUids.indexOf(item.uid).coerceAtLeast(0)
                                val curH = collapsedHeights[item.uid]?.toFloat() ?: defaultCollapsedHeightPx
                                (currentFingerRootY - curH / 2f) - slotTop(curIdx, currentUids)
                            } else 0f

                            RoutineItemCard(
                                index = index,
                                name = ex?.displayName ?: "Unknown exercise",
                                equipment = ex?.equipmentLabel,
                                equipmentType = ex?.equipment,
                                item = item,
                                settings = settings,
                                autoRefs = percentRefsKg[item.exerciseId] ?: ExercisePercentRefs(),
                                onSetFallbackOneRm = { kg -> vm.setFallbackOneRmKg(item.exerciseId, kg) },
                                canUp = index > 0,
                                canDown = index < vm.items.lastIndex,
                                supersetPart = marks.getOrNull(index),
                                onJoinNext = { vm.joinWithNext(index) },
                                onLeaveSuperset = { vm.leaveSuperset(index) },
                                isReordering = isReordering,
                                isBeingDragged = isBeingDragged,
                                dragTranslationY = dragTranslationY,
                                onMeasuredCollapsedHeight = { h -> collapsedHeights[item.uid] = h },
                                onStartDrag = { fingerRootY ->
                                    if (vm.items.size > 1) {
                                        val uids = vm.items.map { it.uid }
                                        if (uids.contains(item.uid)) {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            currentFingerRootY = fingerRootY
                                            draggingUid = item.uid
                                            checkAndSwap()
                                        }
                                    }
                                },
                                onDragFingerRootY = { fingerRootY ->
                                    if (draggingUid == item.uid) {
                                        currentFingerRootY = fingerRootY
                                        checkAndSwap()
                                    }
                                },
                                onEndDrag = {
                                    draggingUid = null
                                    currentFingerRootY = 0f
                                },
                                onChange = { vm.update(index, it) },
                                onReplace = { replacingIndex = index },
                                onRemove = { vm.remove(index) },
                                onMove = { vm.move(index, it) },
                            )
                        }
                    }
                }
            }
            item {
                OutlinedButton({ picker = true }, Modifier.fillMaxWidth()) { Icon(Icons.Filled.Add, null); Text("Add exercise", Modifier.padding(start = 6.dp)) }
            }
        }
    }
    val inRoutine = vm.items.map { it.exerciseId }.toSet()
    if (picker) ExercisePickerDialog(
        onPicked = { ids, superset -> vm.addExercises(ids, superset) }, allowSuperset = true, onCreateNew = { picker = false; onCreateExercise() },
        onDismiss = { picker = false }, alreadyAdded = inRoutine,
    )
    if (replacingIndex != null) {
        ExercisePickerDialog(
            title = "Replace exercise",
            singleSelect = true,
            allowSuperset = false,
            alreadyAdded = inRoutine,
            onPicked = { ids, _ ->
                val newId = ids.firstOrNull()
                val idx = replacingIndex
                if (newId != null && idx != null) vm.replaceExercise(idx, newId)
                replacingIndex = null
            },
            onCreateNew = { replacingIndex = null; onCreateExercise() },
            onDismiss = { replacingIndex = null },
        )
    }
}

@Composable
private fun RoutineItemCard(
    index: Int,
    name: String,
    equipment: String?,
    equipmentType: Equipment?,
    item: RoutineDraftItem,
    settings: AppSettings,
    autoRefs: ExercisePercentRefs,
    onSetFallbackOneRm: (Double) -> Unit,
    canUp: Boolean,
    canDown: Boolean,
    /** Where this exercise sits in its superset (and which color it is drawn in), or null when it is not in one. */
    supersetPart: SupersetMark?,
    onJoinNext: () -> Unit,
    onLeaveSuperset: () -> Unit,
    isReordering: Boolean,
    isBeingDragged: Boolean,
    dragTranslationY: Float,
    onMeasuredCollapsedHeight: (Int) -> Unit,
    onStartDrag: (Float) -> Unit,
    onDragFingerRootY: (Float) -> Unit,
    onEndDrag: () -> Unit,
    onChange: (RoutineDraftItem) -> Unit,
    onReplace: () -> Unit,
    onRemove: () -> Unit,
    onMove: (Int) -> Unit,
) {
    val detailed = item.plan != null
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var titleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val currentOnStartDrag by rememberUpdatedState(onStartDrag)
    val currentOnDragFingerRootY by rememberUpdatedState(onDragFingerRootY)
    val currentOnEndDrag by rememberUpdatedState(onEndDrag)

    val supersetAccent = supersetPart?.let { supersetColor(it.slot) }
    val cardColor = MaterialTheme.colorScheme.surfaceContainerLow.let { if (supersetAccent != null) supersetTint(it, supersetAccent) else it }
    AppCard(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (isBeingDragged) 1f else 0f)
            .graphicsLayer {
                translationY = if (isBeingDragged) dragTranslationY else 0f
                shadowElevation = if (isBeingDragged) 18f else 0f
                scaleX = if (isBeingDragged) 1.02f else 1f
                scaleY = if (isBeingDragged) 1.02f else 1f
            }
            .then(if (isBeingDragged) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(20.dp)) else Modifier)
            .onGloballyPositioned { coords ->
                if (isReordering) onMeasuredCollapsedHeight(coords.size.height)
            },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isBeingDragged) MaterialTheme.colorScheme.surfaceContainerHighest else cardColor,
        ),
    ) {
      Row(Modifier.height(IntrinsicSize.Min)) {
        if (supersetAccent != null) Box(Modifier.width(5.dp).fillMaxHeight().background(supersetAccent))
        Column(Modifier.weight(1f).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(
                    Modifier
                        .weight(1f)
                        .onGloballyPositioned { titleCoords = it }
                        .pointerInput(item.uid) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { offset ->
                                    val rootY = titleCoords?.localToRoot(offset)?.y ?: 0f
                                    currentOnStartDrag(rootY)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val rootY = titleCoords?.localToRoot(change.position)?.y ?: 0f
                                    currentOnDragFingerRootY(rootY)
                                },
                                onDragEnd = { currentOnEndDrag() },
                                onDragCancel = { currentOnEndDrag() },
                            )
                        },
                ) {
                    if (supersetPart != null && supersetAccent != null && !isReordering) Text(
                        "SUPERSET · ${supersetPart.position} of ${supersetPart.size}",
                        style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = supersetAccent,
                    )
                    Text(
                        text = if (isReordering) "${index + 1}. $name" else name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isBeingDragged) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                    if (equipment != null) {
                        val setCount = item.plan?.size ?: item.targetSets
                        Text(
                            text = if (isReordering) "$equipment Â· $setCount set${if (setCount == 1) "" else "s"}" else equipment,
                            style = MaterialTheme.typography.labelMedium,
                            color = muted,
                        )
                    }
                }
                if (isReordering) {
                    Icon(
                        Icons.Filled.DragHandle,
                        contentDescription = "Drag to reorder",
                        tint = if (isBeingDragged) MaterialTheme.colorScheme.primary else muted,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                } else {
                    IconButton(onReplace) { Icon(Icons.Filled.SwapHoriz, "Replace exercise") }
                    IconButton({ onMove(-1) }, enabled = canUp) { Icon(Icons.Filled.ExpandLess, "Move up") }
                    IconButton({ onMove(1) }, enabled = canDown) { Icon(Icons.Filled.ExpandMore, "Move down") }
                    IconButton(onRemove) { Icon(Icons.Filled.Delete, "Remove", tint = MaterialTheme.colorScheme.error) }
                }
            }

            if (!isReordering) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(!detailed, { onChange(item.toSimple()) }, SegmentedButtonDefaults.itemShape(0, 2)) { Text("Simple", maxLines = 1, softWrap = false) }
                    SegmentedButton(detailed, { onChange(item.toDetailed()) }, SegmentedButtonDefaults.itemShape(1, 2)) { Text("Detailed", maxLines = 1, softWrap = false) }
                }
                Text(
                    if (detailed) "Every set spelled out. Leave a weight or reps empty to use what you did last time."
                    else "Just sets and reps. Warm-up sets, drop sets and failure sets are copied from your last session.",
                    style = MaterialTheme.typography.bodySmall, color = muted,
                )

                if (item.plan != null) {
                    SetPlanDetailedEditor(
                        itemUid = item.uid,
                        exerciseName = name,
                        plan = item.plan,
                        equipment = equipmentType,
                        settings = settings,
                        autoRefs = autoRefs,
                        onSetFallbackOneRm = onSetFallbackOneRm,
                        onChange = { onChange(item.copy(plan = it)) },
                    )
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

                // supersets: done back to back, one rest after each round (same as in a workout)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (canDown) TextButton(onJoinNext) {
                        Icon(Icons.Filled.Link, null, Modifier.size(18.dp))
                        Text(
                            if (supersetPart == null) "Superset with next" else "Add next to superset",
                            Modifier.padding(start = 6.dp), maxLines = 1, softWrap = false,
                        )
                    }
                    if (supersetPart != null) TextButton(onLeaveSuperset) {
                        Icon(Icons.Filled.LinkOff, null, Modifier.size(18.dp))
                        Text("Remove", Modifier.padding(start = 6.dp), maxLines = 1, softWrap = false)
                    }
                }
            }
        }
      }
    }
}
