package com.ryang.ironlog.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ryang.ironlog.domain.Timeframe
import com.ryang.ironlog.domain.TimeframePreset
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** A [Timeframe] that survives rotation and a trip to another screen. */
@Composable
fun rememberTimeframe(key: Any? = null): Pair<Timeframe, (Timeframe) -> Unit> {
    var preset by rememberSaveable(key) { mutableStateOf(TimeframePreset.ALL.name) }
    var start by rememberSaveable(key) { mutableStateOf<Long?>(null) }
    var end by rememberSaveable(key) { mutableStateOf<Long?>(null) }
    val timeframe = Timeframe(
        TimeframePreset.entries.firstOrNull { it.name == preset } ?: TimeframePreset.ALL,
        start?.let { LocalDate.ofEpochDay(it) }, end?.let { LocalDate.ofEpochDay(it) },
    )
    return timeframe to { t: Timeframe ->
        preset = t.preset.name
        start = t.customStart?.toEpochDay()
        end = t.customEnd?.toEpochDay()
    }
}

/** A scrolling row of date-range chips: All time, the last 7 days ... this year, and a custom range. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeframeBar(timeframe: Timeframe, onChange: (Timeframe) -> Unit, modifier: Modifier = Modifier) {
    var picking by remember { mutableStateOf(false) }
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TimeframePreset.entries.forEach { p ->
            val label = if (p == TimeframePreset.CUSTOM && timeframe.preset == p && timeframe.customStart != null && timeframe.customEnd != null) {
                val (a, b) = timeframe.range(LocalDate.now())
                "${Fmt.shortDayYear(a!!)} - ${Fmt.shortDayYear(b!!)}"
            } else p.label
            FilterChip(
                selected = timeframe.preset == p,
                onClick = { if (p == TimeframePreset.CUSTOM) picking = true else onChange(Timeframe(p)) },
                label = { Text(label, maxLines = 1) },
            )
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
