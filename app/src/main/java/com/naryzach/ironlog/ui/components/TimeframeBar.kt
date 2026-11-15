package com.naryzach.ironlog.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.naryzach.ironlog.domain.Timeframe
import com.naryzach.ironlog.domain.TimeframePreset
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Timeframes picked so far, by key. They outlive the screen, so a range chosen on an exercise's History tab is still there on its Sessions list. */
private val timeframes = mutableStateMapOf<String, Timeframe>()

/** The timeframe stored under [key] (all time until one is picked) and how to change it. */
@Composable
fun rememberTimeframe(key: String, unified: Boolean = false): Pair<Timeframe, (Timeframe) -> Unit> {
    val isExercise = key.startsWith("exercise-")
    val current = if (unified && isExercise) {
        timeframes["exercise-shared"] ?: timeframes[key] ?: Timeframe()
    } else {
        timeframes[key] ?: Timeframe()
    }
    return current to { t: Timeframe ->
        if (unified && isExercise) {
            timeframes["exercise-shared"] = t
            timeframes[key] = t
        } else {
            timeframes[key] = t
            if (isExercise) timeframes["exercise-shared"] = t
        }
    }
}

/** A dropdown selector for date-range presets: All time, 7 days ... 1 year, and a custom range. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeframeBar(timeframe: Timeframe, onChange: (Timeframe) -> Unit, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }

    val currentLabel = if (timeframe.preset == TimeframePreset.CUSTOM && timeframe.customStart != null && timeframe.customEnd != null) {
        val (a, b) = timeframe.range(LocalDate.now())
        "${Fmt.shortDayYear(a!!)} - ${Fmt.shortDayYear(b!!)}"
    } else timeframe.preset.label

    Box(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.Filled.DateRange,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = currentLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Icon(
                    if (expanded) Icons.Filled.ArrowDropUp else Icons.Filled.ArrowDropDown,
                    contentDescription = "Select timeframe",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            TimeframePreset.entries.forEach { p ->
                val isSelected = timeframe.preset == p
                val itemLabel = if (p == TimeframePreset.CUSTOM && isSelected && timeframe.customStart != null && timeframe.customEnd != null) {
                    val (a, b) = timeframe.range(LocalDate.now())
                    "${Fmt.shortDayYear(a!!)} - ${Fmt.shortDayYear(b!!)}"
                } else p.label

                DropdownMenuItem(
                    text = {
                        Text(
                            text = itemLabel,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    trailingIcon = if (isSelected) {
                        { Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary) }
                    } else null,
                    onClick = {
                        expanded = false
                        if (p == TimeframePreset.CUSTOM) {
                            picking = true
                        } else {
                            onChange(Timeframe(p))
                        }
                    },
                )
            }
        }
    }

    if (picking) {
        val state = rememberDateRangePickerState(
            initialSelectedStartDateMillis = timeframe.customStart?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
            initialSelectedEndDateMillis = timeframe.customEnd?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(
                    enabled = state.selectedStartDateMillis != null,
                    onClick = {
                        val a = state.selectedStartDateMillis!!
                        val b = state.selectedEndDateMillis ?: a
                        onChange(Timeframe(TimeframePreset.CUSTOM, utcDay(a), utcDay(b)))
                        picking = false
                    },
                ) { Text("Apply") }
            },
            dismissButton = { TextButton({ picking = false }) { Text("Cancel") } },
        ) { DateRangePicker(state, modifier = Modifier.weight(1f, fill = false), title = { Text("Show history from...", Modifier.padding(start = 24.dp, top = 16.dp)) }) }
    }
}

private fun utcDay(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
