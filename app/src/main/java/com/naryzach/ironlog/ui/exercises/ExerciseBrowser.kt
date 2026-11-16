package com.naryzach.ironlog.ui.exercises

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.MuscleGroup
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.displayName
import com.naryzach.ironlog.data.equipmentLabel
import com.naryzach.ironlog.ui.components.EmptyState
import com.naryzach.ironlog.ui.components.ExerciseRow

private const val FAVORITES = "favorites"
private const val MOST_USED = "most_used"

private fun splitWords(text: String): List<String> = text.lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }

/**
 * Searchable, filterable exercise list shared by the Exercises tab and the "add exercise" picker.
 * [selected] non-null puts it in multi-select mode (check boxes); [onLongClick] is how a picker enters that mode.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExerciseBrowser(
    exercises: List<ExerciseEntity>,
    modifier: Modifier = Modifier,
    recentExercises: List<ExerciseEntity> = emptyList(),
    workoutCounts: Map<String, Int> = emptyMap(),
    selected: Set<String>? = null,
    onClick: (ExerciseEntity) -> Unit,
    onLongClick: ((ExerciseEntity) -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(bottom = 88.dp),
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf<String?>(null) } // MuscleGroup name, FAVORITES, or MOST_USED
    var equipment by rememberSaveable { mutableStateOf<String?>(null) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var equipmentMenu by remember { mutableStateOf(false) }

    val filtered = remember(exercises, workoutCounts, query, filter, equipment, showArchived) {
        // every word typed has to start a word of the name, equipment or muscles, so "dumbbell bench" finds
        // "Bench Press · Dumbbell" and "row" does not find "Throw"
        val words = splitWords(query)
        val matches = exercises.filter { e ->
            val tokens = splitWords((listOf(e.name, e.displayName, e.equipmentLabel, e.equipment.label) +
                (e.primaryMuscles + e.secondaryMuscles).map { it.label }).joinToString(" "))
            val count = workoutCounts[e.id] ?: 0
            (showArchived || !e.isArchived) &&
                words.all { w -> tokens.any { it.startsWith(w) } } &&
                (filter == null ||
                    (filter == FAVORITES && e.isFavorite) ||
                    (filter == MOST_USED && count > 0) ||
                    e.primaryMuscles.any { it.group.name == filter }) &&
                (equipment == null || e.equipment.name == equipment)
        }
        if (filter == MOST_USED) {
            matches.sortedWith(
                compareByDescending<ExerciseEntity> { workoutCounts[it.id] ?: 0 }
                    .thenByDescending { it.isFavorite }
                    .thenBy { it.displayName.lowercase() },
            )
        } else {
            matches.sortedWith(
                compareByDescending<ExerciseEntity> { it.isFavorite }
                    .thenBy { it.displayName.lowercase() }
                    .thenBy { it.equipmentLabel },
            )
        }
    }

    val matchingRecent = remember(recentExercises, workoutCounts, query, filter, equipment, showArchived) {
        if (query.isNotEmpty() || recentExercises.isEmpty() || filter == MOST_USED) emptyList()
        else {
            recentExercises.filter { e ->
                (showArchived || !e.isArchived) &&
                    (filter == null || (filter == FAVORITES && e.isFavorite) ||
                        e.primaryMuscles.any { it.group.name == filter }) &&
                    (equipment == null || e.equipment.name == equipment)
            }
        }
    }

    Column(modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = { Text("Search exercises", maxLines = 1) },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = { if (query.isNotEmpty()) IconButton({ query = "" }) { Icon(Icons.Filled.Clear, "Clear") } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        )
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(selected = filter == null && equipment == null, onClick = { filter = null; equipment = null }, label = { Text("All") })
            }
            item {
                FilterChip(
                    selected = filter == FAVORITES, onClick = { filter = if (filter == FAVORITES) null else FAVORITES },
                    label = { Text("Favourites", maxLines = 1, softWrap = false) }, leadingIcon = { Icon(Icons.Filled.Star, null, Modifier.padding(0.dp)) },
                )
            }
            if (workoutCounts.isNotEmpty()) {
                item {
                    FilterChip(
                        selected = filter == MOST_USED,
                        onClick = { filter = if (filter == MOST_USED) null else MOST_USED },
                        label = { Text("Most used", maxLines = 1, softWrap = false) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.TrendingUp, null, Modifier.size(18.dp)) },
                    )
                }
            }
            items(MuscleGroup.entries) { g ->
                FilterChip(selected = filter == g.name, onClick = { filter = if (filter == g.name) null else g.name }, label = { Text(g.label) })
            }
            item {
                Column {
                    FilterChip(
                        selected = equipment != null, onClick = { equipmentMenu = true },
                        label = { Text(equipment?.let { n -> Equipment.valueOf(n).label } ?: "Equipment") },
                    )
                    DropdownMenu(expanded = equipmentMenu, onDismissRequest = { equipmentMenu = false }) {
                        DropdownMenuItem(text = { Text("Any equipment") }, onClick = { equipment = null; equipmentMenu = false })
                        Equipment.entries.forEach { eq ->
                            DropdownMenuItem(text = { Text(eq.label) }, onClick = { equipment = eq.name; equipmentMenu = false })
                        }
                    }
                }
            }
            item {
                FilterChip(selected = showArchived, onClick = { showArchived = !showArchived }, label = { Text("Archived") })
            }
        }
        if (filtered.isEmpty() && matchingRecent.isEmpty()) {
            EmptyState(Icons.Filled.FitnessCenter, "No exercises found", "Try a different search or filter, or create your own exercise.")
        } else {
            LazyColumn(contentPadding = contentPadding) {
                if (matchingRecent.isNotEmpty()) {
                    item(key = "header_recent") {
                        Text(
                            "RECENT",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
                        )
                    }
                    items(matchingRecent, key = { "recent_${it.id}" }) { ex ->
                        ExerciseRow(
                            exercise = ex,
                            onClick = { onClick(ex) },
                            onLongClick = onLongClick?.let { long -> { long(ex) } },
                            modifier = Modifier.animateItem(),
                            leading = if (selected != null) {
                                { Checkbox(checked = ex.id in selected, onCheckedChange = { onClick(ex) }) }
                            } else null,
                            trailing = {
                                val count = workoutCounts[ex.id] ?: 0
                                val labelText = if (count > 0) "Recent · ${count}×" else "Recent"
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.History,
                                            contentDescription = null,
                                            modifier = Modifier.size(12.dp),
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                        Text(
                                            labelText,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            },
                        )
                        HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                    item(key = "header_all") {
                        Text(
                            "ALL EXERCISES",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
                        )
                    }
                }
                items(filtered, key = { it.id }) { ex ->
                    val count = workoutCounts[ex.id] ?: 0
                    ExerciseRow(
                        exercise = ex,
                        onClick = { onClick(ex) },
                        onLongClick = onLongClick?.let { long -> { long(ex) } },
                        modifier = Modifier.animateItem(),
                        leading = if (selected != null) {
                            { Checkbox(checked = ex.id in selected, onCheckedChange = { onClick(ex) }) }
                        } else null,
                        trailing = when {
                            ex.isArchived -> ({
                                Text("archived", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                            })
                            count > 0 -> ({
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                ) {
                                    Text(
                                        "${count}×",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            })
                            else -> null
                        },
                    )
                    HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}
