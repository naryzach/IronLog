package com.naryzach.ironlog.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naryzach.ironlog.data.Muscle
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.data.settings.VolumeSortOrder
import com.naryzach.ironlog.data.settings.WeekStartPref
import com.naryzach.ironlog.ui.components.SectionTitle
import com.naryzach.ironlog.ui.components.container
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StatsSettingsScreen(onBack: () -> Unit) {
    val c = container()
    val settings by c.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val scope = rememberCoroutineScope()
    var showMuscleFilter by rememberSaveable { mutableStateOf(false) }
    val excludedCount = settings.excludedSecondaryMuscles.size
    val includedCount = Muscle.entries.size - excludedCount

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Stats & volume tracking") },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 96.dp),
        ) {
            SectionTitle("Muscle volume tracker", Modifier.padding(horizontal = 16.dp))
            SwitchRow(
                "Track weekly MEV / MAV / MRV volume",
                settings.volumeLandmarksEnabled,
                "Off uses the classic set tracker (~10 sets/week comparison). On tracks MEV, MAV, and MRV weekly thresholds with a This Week view.",
            ) { scope.launch { c.settings.setVolumeLandmarksEnabled(it) } }

            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Week resets on", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    WeekStartPref.entries.forEachIndexed { i, pref ->
                        SegmentedButton(
                            settings.weekStart == pref,
                            { scope.launch { c.settings.setWeekStart(pref) } },
                            SegmentedButtonDefaults.itemShape(i, WeekStartPref.entries.size),
                        ) {
                            Text(pref.label)
                        }
                    }
                }
                Text(
                    "\"This week\" resets at 00:00 on that day. \"7 days\", \"30 days\", and \"90 days\" are rolling windows (shown as weekly averages with /w when MEV/MAV/MRV is enabled).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sort muscles by", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    VolumeSortOrder.entries.forEachIndexed { i, order ->
                        SegmentedButton(
                            settings.volumeSortOrder == order,
                            { scope.launch { c.settings.setVolumeSortOrder(order) } },
                            SegmentedButtonDefaults.itemShape(i, VolumeSortOrder.entries.size),
                        ) {
                            Text(order.label)
                        }
                    }
                }
                Text(
                    "Sets orders most worked first. Group orders by Chest, Back, Shoulders, Arms, Core, and Legs. Zone groups by Over MRV down to Below MEV (or status in classic mode).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SectionTitle("Secondary muscle sets (0.5×)", Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            SwitchRow(
                "Count secondary muscles as 0.5× sets",
                settings.countSecondaryMusclesHalf,
                "When on, assisting muscles earn 0.5 sets (e.g. Bench Press adds 0.5 to Triceps). When off, only primary muscles count (1.0 set).",
            ) { scope.launch { c.settings.setCountSecondaryMusclesHalf(it) } }

            if (settings.countSecondaryMusclesHalf) {
                ListItem(
                    headlineContent = { Text("Per-muscle secondary filter") },
                    supportingContent = {
                        Text(
                            if (excludedCount == 0) "All ${Muscle.entries.size} muscles earn 0.5× when secondary"
                            else "$includedCount of ${Muscle.entries.size} included · tap a muscle below to toggle",
                        )
                    },
                    trailingContent = {
                        Icon(if (showMuscleFilter) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null)
                    },
                    modifier = Modifier.clickable { showMuscleFilter = !showMuscleFilter },
                )
                AnimatedVisibility(visible = showMuscleFilter) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Tap any muscle to turn OFF its 0.5× secondary credit (direct primary sets always still count):",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Muscle.entries.forEach { m ->
                                val included = m.name !in settings.excludedSecondaryMuscles
                                FilterChip(
                                    selected = included,
                                    onClick = { scope.launch { c.settings.setMuscleSecondaryIncluded(m, !included) } },
                                    leadingIcon = if (included) {
                                        { Icon(Icons.Filled.Check, null) }
                                    } else null,
                                    label = { Text(m.label) },
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            }

            SectionTitle("Exercise history", Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            SwitchRow(
                "Use same timeframe for all exercises",
                settings.unifiedExerciseTimeframe,
                "When on, choosing a timeframe (like 3 months) on one exercise applies to all exercises. When off, each exercise remembers its own timeframe.",
            ) { scope.launch { c.settings.setUnifiedExerciseTimeframe(it) } }
        }
    }
}
