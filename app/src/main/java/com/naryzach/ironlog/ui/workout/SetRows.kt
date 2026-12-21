package com.naryzach.ironlog.ui.workout

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import kotlinx.coroutines.delay
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.os.SystemClock
import com.naryzach.ironlog.StopwatchMath
import com.naryzach.ironlog.StopwatchState
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.TrackType
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.db.SetEntity
import com.naryzach.ironlog.data.formatWeight
import com.naryzach.ironlog.domain.OneRepMax
import com.naryzach.ironlog.domain.SetFill
import com.naryzach.ironlog.ui.components.SetTypeMenuItemIcon
import com.naryzach.ironlog.ui.components.FitText
import kotlin.math.abs

/** A small, dense numeric input - much easier to use in a table of sets than a full OutlinedTextField. */
@Composable
fun CompactField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Number,
    highlight: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val bg = if (highlight) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerHighest
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.height(36.dp),
        singleLine = true,
        textStyle = TextStyle(
            color = MaterialTheme.colorScheme.onSurface, fontSize = MaterialTheme.typography.bodyLarge.fontSize,
            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
        ),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(8.dp)).background(bg).padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (value.isEmpty()) Text(placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                        inner()
                    }
                    trailing?.invoke()
                }
            }
        },
    )
}

/**
 * What a timed set needs to run its stopwatch: [state] is the stopwatch running in this workout (for any set, or null).
 * Only passed while the workout is in progress.
 */
class SetTimer(
    val state: StopwatchState?,
    val onStart: (setId: String, targetSec: Int) -> Unit,
    val onStop: () -> Unit,
)

/** The whole seconds on [state]'s stopwatch, ticking once a second; 0 when [state] is null. */
@Composable
fun rememberStopwatchSeconds(state: StopwatchState?): Int {
    val startedAt = state?.startedAt
    val frozen = state?.frozenSec
    var now by remember(startedAt) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(startedAt, frozen) {
        if (startedAt == null || frozen != null) return@LaunchedEffect
        while (true) {
            now = SystemClock.elapsedRealtime()
            delay(StopwatchMath.msToNextTick(startedAt, now))
        }
    }
    return when {
        startedAt == null -> 0
        frozen != null -> frozen
        else -> StopwatchMath.elapsedSeconds(startedAt, now)
    }
}

/** The seconds box of a set whose stopwatch is running: same size and place as the plain one, counting up. */
@Composable
private fun RunningTimerField(seconds: Int, target: Int, onStop: () -> Unit, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    Row(
        modifier.height(36.dp).clip(RoundedCornerShape(8.dp)).background(color.copy(alpha = 0.16f))
            .clickable(onClickLabel = "Stop the timer", onClick = onStop).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.Bottom) {
            Text(
                "$seconds", color = color, fontWeight = FontWeight.SemiBold, maxLines = 1,
                style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
            )
            if (target > 0) Text(
                "/$target", Modifier.padding(start = 2.dp, bottom = 2.dp), maxLines = 1,
                style = MaterialTheme.typography.labelSmall, color = color.copy(alpha = 0.6f),
            )
        }
        Icon(Icons.Filled.Stop, "Stop the timer", Modifier.size(24.dp).padding(2.dp), tint = color)
    }
}

private fun sameDisplay(a: Double, b: Double) = abs(a - b) < 0.005

/** Parses what the user typed, tolerating a decimal comma. */
private fun parseNumber(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()

private fun displayText(value: Double): String = if (value == 0.0) "" else formatWeight(value)

fun previousText(p: SetEntity?, unit: WeightUnit, track: TrackType?): String = when {
    p == null -> "-"
    track == TrackType.DURATION -> "${p.durationSec}s"
    track == TrackType.BODYWEIGHT_REPS && p.weightKg == 0.0 -> "BW × ${p.reps}"
    track == TrackType.BODYWEIGHT_REPS -> "+${formatWeight(unit.fromKg(p.weightKg))} × ${p.reps}"
    else -> "${formatWeight(unit.fromKg(p.weightKg))} × ${p.reps}"
}

/** What an empty weight box suggests: last time's weight, else "BW" for bodyweight moves, else 0. */
fun weightPlaceholder(p: SetEntity?, unit: WeightUnit, track: TrackType?): String = when {
    p != null && p.weightKg > 0.0 -> formatWeight(unit.fromKg(p.weightKg))
    track == TrackType.BODYWEIGHT_REPS -> "BW"
    else -> "0"
}

/** What an empty reps (or seconds) box suggests. */
fun repsPlaceholder(p: SetEntity?, track: TrackType?): String = when {
    track == TrackType.DURATION -> p?.durationSec?.takeIf { it > 0 }?.toString() ?: "sec"
    else -> p?.reps?.takeIf { it > 0 }?.toString() ?: "0"
}

fun isPersonalRecord(set: SetEntity, best: ExerciseBest?): Boolean {
    if (best == null || !set.completed || set.type == SetType.WARMUP || set.weightKg <= 0 || set.reps <= 0) return false
    val e1rm = OneRepMax.estimate(set.weightKg, set.reps) ?: 0.0
    return set.weightKg > best.weightKg + 1e-6 || e1rm > best.e1rmKg + 1e-6
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun SetRow(
    index: Int,
    set: SetEntity,
    previous: SetEntity?,
    /** The numbers an empty set suggests (and takes when ticked): last time's, or the set before this one. */
    placeholder: SetEntity?,
    exercise: ExerciseEntity?,
    unit: WeightUnit,
    isPr: Boolean,
    canShowPlates: Boolean,
    onChange: (SetEntity) -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onPlates: () -> Unit,
    /** Gives a timed set a stopwatch; null for no stopwatch (a finished workout). */
    timer: SetTimer? = null,
) {
    val track = exercise?.trackType ?: TrackType.WEIGHT_REPS
    val showWeight = track != TrackType.DURATION
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current

    // Local text so typing "8." or clearing the field isn't fought by the database round-trip.
    var weightText by remember(set.id) { mutableStateOf(displayText(unit.fromKg(set.weightKg))) }
    // (keyed on the tracking type too: the exercise can arrive a moment after the set, and a timed set must not stay blank)
    var repsText by remember(set.id, track) { mutableStateOf(if (track == TrackType.DURATION) displayText(set.durationSec.toDouble()) else displayText(set.reps.toDouble())) }
    // Pick up changes made elsewhere (plate sheet, unit switch, toggle autofill) - but never while the user is
    // typing in the field: a stale database echo of an earlier keystroke would otherwise overwrite newer ones.
    var weightFocused by remember { mutableStateOf(false) }
    var repsFocused by remember { mutableStateOf(false) }
    LaunchedEffect(set.weightKg, unit, weightFocused) {
        if (weightFocused) return@LaunchedEffect
        val shown = unit.fromKg(set.weightKg)
        if (!sameDisplay(parseNumber(weightText) ?: 0.0, shown)) weightText = displayText(shown)
    }
    LaunchedEffect(set.reps, set.durationSec, repsFocused, track) {
        if (repsFocused) return@LaunchedEffect
        val v = (if (track == TrackType.DURATION) set.durationSec else set.reps).toDouble()
        if (!sameDisplay(parseNumber(repsText) ?: 0.0, v)) repsText = displayText(v)
    }
    val focusManager = LocalFocusManager.current

    var menu by remember { mutableStateOf(false) }
    val done = set.completed
    val rowBg = if (done) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface.copy(alpha = 0f)

    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(rowBg)) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 1.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.width(34.dp)) {
            val typeColor = when (set.type) {
                SetType.WARMUP -> MaterialTheme.colorScheme.tertiary
                SetType.DROP -> MaterialTheme.colorScheme.secondary
                SetType.FAILURE -> MaterialTheme.colorScheme.error
                SetType.NORMAL -> MaterialTheme.colorScheme.onSurface
            }
            val badgeBg = if (set.isTrainingWeight) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface.copy(alpha = 0f)
            val badgeColor = if (set.isTrainingWeight) MaterialTheme.colorScheme.onPrimaryContainer else typeColor
            Box(
                Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(badgeBg).clickable { menu = true },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    when {
                        set.isTrainingWeight -> "TW"
                        set.type == SetType.NORMAL -> "$index"
                        else -> set.type.short
                    },
                    fontWeight = FontWeight.Bold,
                    color = badgeColor,
                    style = if (set.isTrainingWeight) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyLarge,
                )
            }
            DropdownMenu(menu, { menu = false }) {
                SetType.entries.forEach { t ->
                    DropdownMenuItem(
                        text = { Text(t.label) },
                        leadingIcon = { SetTypeMenuItemIcon(t) },
                        onClick = { menu = false; onChange(set.copy(type = t)) },
                        trailingIcon = if (t == set.type) ({ Icon(Icons.Filled.Check, null) }) else null,
                    )
                }
                DropdownMenuItem(
                    text = { Text("Delete set", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                    onClick = { menu = false; onDelete() },
                )
            }
        }

        // tapping last time's numbers copies them into this set (as real values, not the faint suggestion)
        val canUsePrevious = previous != null && !isPr
        Box(
            Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                .then(
                    if (canUsePrevious) Modifier.clickable(onClickLabel = "Use last time's numbers") { focusManager.clearFocus(); onChange(SetFill.take(set, previous!!, track)) }
                    else Modifier,
                )
                .padding(vertical = 3.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (isPr) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.EmojiEvents, "Personal record", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
                    Text(" PR", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.labelLarge)
                }
            } else {
                FitText(
                    previousText(previous, unit, track),
                    MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant), minSize = 10.sp,
                )
            }
        }

        if (showWeight) {
            val weightHint = when {
                set.trainingWeightPercent != null -> "${formatWeight(set.trainingWeightPercent)}%"
                set.isTrainingWeight && (placeholder == null || placeholder.weightKg <= 0.0) -> "TW"
                else -> weightPlaceholder(placeholder, unit, track)
            }
            CompactField(
                value = weightText,
                onValueChange = { raw ->
                    val cleaned = raw.filter { it.isDigit() || it == '.' || it == ',' }
                    weightText = cleaned
                    onChange(set.copy(weightKg = unit.toKg((parseNumber(cleaned) ?: 0.0).coerceAtLeast(0.0))))
                },
                placeholder = weightHint,
                keyboardType = KeyboardType.Decimal,
                highlight = set.isTrainingWeight && !done,
                modifier = Modifier.width(if (canShowPlates && weightFocused) 96.dp else 72.dp).onFocusChanged { weightFocused = it.isFocused },
                trailing = if (canShowPlates && weightFocused) ({
                    Icon(
                        Icons.Filled.Scale, "Show how to load this weight",
                        Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).clickable {
                            // the number pad starts closing in the same instant the diagram starts opening, instead of
                            // the diagram waiting on it (and the pad not coming back when the diagram is closed)
                            keyboard?.hide()
                            focusManager.clearFocus()
                            onPlates()
                        }.padding(4.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }) else null,
            )
        }
        // a timed set can be timed: a small play button in the seconds box, then the count takes its place until stopped
        val timed = timer != null && track == TrackType.DURATION && !done
        val timerHere = timed && timer?.state?.setId == set.id
        val timerElsewhere = timed && timer?.state != null && !timerHere
        if (timerHere && timer?.state != null) {
            RunningTimerField(
                seconds = rememberStopwatchSeconds(timer.state), target = timer.state.targetSec,
                onStop = { timer.onStop() }, modifier = Modifier.width(100.dp),
            )
        } else CompactField(
            value = repsText,
            onValueChange = { raw ->
                val cleaned = raw.filter { it.isDigit() }.take(4)
                repsText = cleaned
                val n = cleaned.toIntOrNull() ?: 0
                onChange(if (track == TrackType.DURATION) set.copy(durationSec = n) else set.copy(reps = n))
            },
            placeholder = repsPlaceholder(placeholder, track),
            modifier = Modifier.width(if (showWeight) 64.dp else 100.dp).onFocusChanged { repsFocused = it.isFocused },
            trailing = when {
                timed && !timerElsewhere -> ({
                    Icon(
                        Icons.Filled.PlayArrow, "Start the timer",
                        Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).clickable {
                            focusManager.clearFocus()
                            repsFocused = false
                            // beat last time's time (or the one typed): a short buzz when it is reached
                            timer?.onStart(set.id, if (set.durationSec > 0) set.durationSec else placeholder?.durationSec ?: 0)
                        }.padding(3.dp),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                    )
                })
                set.rpe != null && !repsFocused -> ({
                    Text("@${formatWeight(set.rpe)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                })
                else -> null
            },
        )
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(8.dp))
                .background(if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable { focusManager.clearFocus(); onToggle() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Check, if (done) "Mark set not done" else "Mark set done",
                tint = if (done) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
        }
    }
    // the strip appears under the focused row, which may be right at the edge of the keyboard: scroll it into view
    val stripInView = remember { BringIntoViewRequester() }
    LaunchedEffect(repsFocused) { if (repsFocused) { delay(200); stripInView.bringIntoView() } }
    AnimatedVisibility(visible = repsFocused && track != TrackType.DURATION, modifier = Modifier.bringIntoViewRequester(stripInView)) {
        RpeStrip(set.rpe) { onChange(set.copy(rpe = it)) }
    }
    }
}

/** How hard the set felt, 6 to 10 in halves. Shown under the set while its reps are being typed; tap the chosen one again to clear it. */
@Composable
private fun RpeStrip(selected: Double?, onPick: (Double?) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 40.dp, end = 4.dp, top = 2.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("RPE", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        listOf(6.0, 6.5, 7.0, 7.5, 8.0, 8.5, 9.0, 9.5, 10.0).forEach { v ->
            val on = selected != null && abs(selected - v) < 0.01
            Box(
                Modifier.height(32.dp).widthIn(min = 40.dp).clip(RoundedCornerShape(8.dp))
                    .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable { onPick(if (on) null else v) }.padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    formatWeight(v), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
fun SetHeader(track: TrackType, unit: WeightUnit, canShowPlates: Boolean) {
    val style = MaterialTheme.typography.labelMedium
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("SET", Modifier.width(34.dp), style = style, color = color, textAlign = TextAlign.Center)
        FitText("PREVIOUS", style.copy(color = color, textAlign = TextAlign.Center), Modifier.weight(1f), minSize = 8.sp)
        if (track != TrackType.DURATION) {
            Text(
                if (track == TrackType.BODYWEIGHT_REPS) "+${unit.label.uppercase()}" else unit.label.uppercase(),
                Modifier.width(72.dp), style = style, color = color, textAlign = TextAlign.Center,
            )
        }
        Text(if (track == TrackType.DURATION) "SECONDS" else "REPS", Modifier.width(if (track == TrackType.DURATION) 100.dp else 64.dp), style = style, color = color, textAlign = TextAlign.Center)
        Spacer(Modifier.width(40.dp))
    }
}
