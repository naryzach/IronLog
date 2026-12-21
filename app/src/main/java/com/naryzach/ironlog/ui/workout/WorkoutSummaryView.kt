package com.naryzach.ironlog.ui.workout

import com.naryzach.ironlog.data.equipmentLabel
import com.naryzach.ironlog.data.displayName
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.naryzach.ironlog.data.Muscle
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.TrackType
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.db.SetEntity
import com.naryzach.ironlog.data.db.WorkoutFull
import com.naryzach.ironlog.data.formatDuration
import com.naryzach.ironlog.data.formatWeight
import com.naryzach.ironlog.domain.ExerciseSummary
import com.naryzach.ironlog.domain.PrEvent
import com.naryzach.ironlog.domain.SupersetMark
import com.naryzach.ironlog.domain.SupersetMarks
import com.naryzach.ironlog.domain.WorkoutSummary
import com.naryzach.ironlog.ui.body.MuscleMap
import com.naryzach.ironlog.ui.components.AppCard
import com.naryzach.ironlog.ui.components.Fmt
import com.naryzach.ironlog.ui.components.StatTile
import com.naryzach.ironlog.ui.theme.supersetColor
import com.naryzach.ironlog.ui.theme.supersetTint

/** "185 lb × 8", "BW × 12", "+25 lb × 8", "1:30" - how one set reads in the summary. */
internal fun setText(set: SetEntity, track: TrackType, unit: WeightUnit, withRpe: Boolean = false): String {
    val base = when (track) {
        TrackType.DURATION -> formatDuration(set.durationSec.toLong())
        TrackType.BODYWEIGHT_REPS ->
            if (set.weightKg > 0) "+${formatWeight(unit.fromKg(set.weightKg))} ${unit.label} × ${set.reps}" else "BW × ${set.reps}"
        else ->
            if (set.weightKg > 0) "${formatWeight(unit.fromKg(set.weightKg))} ${unit.label} × ${set.reps}" else "${set.reps} reps"
    }
    return if (withRpe && set.rpe != null) "$base  @${formatWeight(set.rpe)}" else base
}

/**
 * The read-only view of a finished workout: when it happened, the headline numbers, which muscles it hit,
 * and what you did on each exercise. Editing is one tap away ([onEdit]).
 */
@Composable
fun WorkoutSummaryView(
    workout: WorkoutFull,
    exercises: Map<String, ExerciseEntity>,
    records: Map<String, PrEvent>,
    unit: WeightUnit,
    onOpenExercise: (String) -> Unit,
    onEdit: () -> Unit,
    onRepeat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val summary = remember(workout, exercises, records) { WorkoutSummary.of(workout, exercises, records) }
    val supersetMarks = remember(summary) { SupersetMarks.of(summary.exercises.map { it.entry.supersetId }) }
    val w = workout.workout

    LazyColumn(
        modifier,
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
                Text(Fmt.fullDate(w.startedAt), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    if (w.finishedAt != null) "${Fmt.time(w.startedAt)} – ${Fmt.time(w.finishedAt)}" else Fmt.time(w.startedAt),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Duration", Fmt.durationShort(summary.durationMs), Modifier.weight(1f))
                    StatTile("Volume", Fmt.volume(summary.volumeKg, unit), Modifier.weight(1f))
                    StatTile("Sets", "${summary.sets}", Modifier.weight(1f), sub = if (summary.warmupSets > 0) "${summary.warmupSets} warm-up" else null)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Exercises", "${summary.exercises.size}", Modifier.weight(1f))
                    StatTile("Reps", "${summary.reps}", Modifier.weight(1f))
                    StatTile("Records", "${summary.records}", Modifier.weight(1f))
                }
            }
        }
        if (summary.muscleLoad.isNotEmpty()) item { MusclesWorked(summary.muscleLoad) }
        if (w.notes.isNotBlank()) item {
            AppCard(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Notes", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(w.notes, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        itemsIndexed(summary.exercises, key = { _, ex -> ex.entry.id }) { i, ex ->
            ExerciseSummaryCard(ex, unit, supersetMarks.getOrNull(i), onOpen = { onOpenExercise(ex.entry.exerciseId) })
        }
        item {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onEdit, Modifier.weight(1f)) {
                    Icon(Icons.Filled.Edit, null, Modifier.size(18.dp)); Text("Edit workout", Modifier.padding(start = 8.dp))
                }
                FilledTonalButton(onRepeat, Modifier.weight(1f)) {
                    Icon(Icons.Filled.Replay, null, Modifier.size(18.dp)); Text("Repeat", Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun MusclesWorked(load: Map<Muscle, Double>) {
    val top = remember(load) { load.entries.sortedByDescending { it.value }.take(6) }
    val peak = top.first().value
    // a light tint for anything worked at all, so a muscle hit by a single set still shows on the chart
    val heat = remember(load) { Muscle.entries.associateWith { m -> load[m]?.let { (0.3 + 0.7 * it / peak).toFloat() } ?: 0f } }
    AppCard(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            MuscleMap(Modifier.weight(1.1f), heat = heat, showLabels = false)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Muscles worked", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                top.forEach { (m, sets) ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(m.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${formatWeight(sets)} ${if (sets == 1.0) "set" else "sets"}",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExerciseSummaryCard(ex: ExerciseSummary, unit: WeightUnit, superset: SupersetMark?, onOpen: () -> Unit) {
    val track = ex.exercise?.trackType ?: TrackType.WEIGHT_REPS
    val accent = superset?.let { supersetColor(it.slot) }
    val cardColor = MaterialTheme.colorScheme.surfaceContainerLow.let { if (accent != null) supersetTint(it, accent) else it }
    AppCard(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor),
    ) {
        // a superset's color runs down the left edge of every one of its cards (the card clips it to its corners)
        val edge = Modifier.fillMaxWidth().drawBehind { if (accent != null) drawRect(accent, size = Size(5.dp.toPx(), size.height)) }
        Column(edge.padding(start = if (accent != null) 19.dp else 14.dp, top = 14.dp, end = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth().clickable(onClick = onOpen), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    if (superset != null && accent != null) Text(
                        "SUPERSET · ${superset.position} of ${superset.size}",
                        style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = accent,
                    )
                    Text(ex.exercise?.displayName ?: "Unknown exercise", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    val sub = listOfNotNull(
                        ex.exercise?.equipmentLabel,
                        ex.best?.takeIf { track != TrackType.DURATION }?.let { "Best ${setText(it, track, unit)}" },
                    ).joinToString(" · ")
                    if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (ex.record != null) Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.EmojiEvents, "Personal record", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.tertiary)
                    Text(" PR", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.labelLarge)
                }
            }
            if (ex.entry.notes.isNotBlank()) Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top,
            ) {
                Icon(Icons.AutoMirrored.Filled.Notes, "Note", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(ex.entry.notes, style = MaterialTheme.typography.bodyMedium)
            }

            if (ex.sets.isEmpty()) {
                Text("No sets logged", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                var workIndex = 0
                ex.sets.forEach { set ->
                    if (set.type != SetType.WARMUP) workIndex++
                    val typeColor = when (set.type) {
                        SetType.WARMUP -> MaterialTheme.colorScheme.tertiary
                        SetType.DROP -> MaterialTheme.colorScheme.secondary
                        SetType.FAILURE -> MaterialTheme.colorScheme.error
                        SetType.NORMAL -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (set.type == SetType.NORMAL) "$workIndex" else set.type.short,
                            Modifier.width(32.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, color = typeColor,
                        )
                        Text(setText(set, track, unit, withRpe = true), Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.bodyLarge)
                        if (set.id == ex.recordSetId) Icon(Icons.Filled.EmojiEvents, "Personal record", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
        }
    }
}
