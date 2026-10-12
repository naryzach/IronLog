package com.ryang.ironlog.ui.exercises

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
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
import com.ryang.ironlog.data.Equipment
import com.ryang.ironlog.data.MuscleGroup
import com.ryang.ironlog.data.db.ExerciseEntity
import com.ryang.ironlog.data.displayName
import com.ryang.ironlog.data.equipmentLabel
import com.ryang.ironlog.ui.components.EmptyState
import com.ryang.ironlog.ui.components.ExerciseRow

private val FAVORITES = "favorites"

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
    selected: Set<String>? = null,
    onClick: (ExerciseEntity) -> Unit,
    onLongClick: ((ExerciseEntity) -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(bottom = 88.dp),
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf<String?>(null) } // MuscleGroup name or FAVORITES
    var equipment by rememberSaveable { mutableStateOf<String?>(null) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var equipmentMenu by remember { mutableStateOf(false) }

    val filtered = remember(exercises, query, filter, equipment, showArchived) {
        // every word typed has to start a word of the name, equipment or muscles, so "dumbbell bench" finds
        // "Bench Press · Dumbbell" and "row" does not find "Throw"
        val words = splitWords(query)
        exercises.filter { e ->
            val tokens = splitWords((listOf(e.name, e.displayName, e.equipmentLabel, e.equipment.label) +
                (e.primaryMuscles + e.secondaryMuscles).map { it.label }).joinToString(" "))
            (showArchived || !e.isArchived) &&
                words.all { w -> tokens.any { it.startsWith(w) } } &&
                (filter == null || (filter == FAVORITES && e.isFavorite) ||
                    e.primaryMuscles.any { it.group.name == filter }) &&
                (equipment == null || e.equipment.name == equipment)
        }.sortedWith(compareByDescending<ExerciseEntity> { it.isFavorite }.thenBy { it.displayName.lowercase() }.thenBy { it.equipmentLabel })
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
                    label = { Text("Favourites") }, leadingIcon = { Icon(Icons.Filled.Star, null, Modifier.padding(0.dp)) },
                )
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
        if (filtered.isEmpty()) {
            EmptyState(Icons.Filled.FitnessCenter, "No exercises found", "Try a different search or filter, or create your own exercise.")
        } else {
            LazyColumn(contentPadding = contentPadding) {
                items(filtered, key = { it.id }) { ex ->
                    ExerciseRow(
                        exercise = ex,
                        onClick = { onClick(ex) },
                        onLongClick = onLongClick?.let { long -> { long(ex) } },
                        modifier = Modifier.animateItem(),
                        leading = if (selected != null) {
                            { Checkbox(checked = ex.id in selected, onCheckedChange = { onClick(ex) }) }
                        } else null,
                        trailing = if (ex.isArchived) {
                            { Text("archived", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline) }
                        } else null,
                    )
                    HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}
