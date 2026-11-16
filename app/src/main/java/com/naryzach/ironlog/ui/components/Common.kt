package com.naryzach.ironlog.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.CardColors
import androidx.compose.ui.graphics.Shape
import com.naryzach.ironlog.ui.theme.LocalCleanStyle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.naryzach.ironlog.AppContainer
import com.naryzach.ironlog.IronLogApp
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.displayName
import com.naryzach.ironlog.data.equipmentLabel
import com.naryzach.ironlog.ui.figure.DemoBuilder
import com.naryzach.ironlog.ui.figure.ExerciseStill
import com.naryzach.ironlog.ui.figure.FigureAnimations
import com.naryzach.ironlog.data.formatDuration
import com.naryzach.ironlog.data.formatWeight
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Creates a ViewModel wired to the app's hand-rolled dependency container. */
@Composable
inline fun <reified VM : ViewModel> appViewModel(key: String? = null, crossinline create: (AppContainer) -> VM): VM {
    val container = (LocalContext.current.applicationContext as IronLogApp).container
    return viewModel(
        key = key,
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = create(container) as T
        },
    )
}

@Composable
fun container(): AppContainer = (LocalContext.current.applicationContext as IronLogApp).container

/** A card that follows the app style: in Clean it becomes a hairline-outlined, tighter-cornered box. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    colors: CardColors = CardDefaults.cardColors(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val clean = LocalCleanStyle.current
    Card(
        modifier = modifier,
        shape = if (clean) RoundedCornerShape(10.dp) else shape,
        colors = colors,
        border = if (clean) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
        content = content,
    )
}

object Fmt {
    private val zone get() = ZoneId.systemDefault()
    private val dateFmt get() = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
    private val timeFmt get() = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    private val fullDateFmt get() = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)
    private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy")
    private val dayShort = DateTimeFormatter.ofPattern("MMM d")

    fun date(millis: Long): String = dateFmt.format(Instant.ofEpochMilli(millis).atZone(zone))
    fun time(millis: Long): String = timeFmt.format(Instant.ofEpochMilli(millis).atZone(zone))
    private val dayYearFmt = DateTimeFormatter.ofPattern("MMM d, yyyy")
    private val weekdayYearFmt = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")

    /** "Oct 8, 2026" */
    fun shortDayYear(date: LocalDate): String = dayYearFmt.format(date)

    /** "Today", "Yesterday", or "Thu, Oct 8, 2026" - history always says which year. */
    fun relativeDayYear(millis: Long): String {
        val d = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        val today = LocalDate.now(zone)
        return when (d) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            else -> weekdayYearFmt.format(d)
        }
    }

    /** "Monday, October 5, 2026" */
    fun fullDate(millis: Long): String = fullDateFmt.format(Instant.ofEpochMilli(millis).atZone(zone))
    fun month(millis: Long): String = monthFmt.format(Instant.ofEpochMilli(millis).atZone(zone))
    fun shortDay(date: LocalDate): String = dayShort.format(date)

    /** "Today", "Yesterday", "Mon, Oct 5" ... */
    fun relativeDay(millis: Long): String {
        val d = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        val today = LocalDate.now(zone)
        return when (d) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            else -> DateTimeFormatter.ofPattern("EEE, MMM d").format(d)
        }
    }

    /** "1 set", "3 sets". */
    fun count(n: Int, noun: String): String = "$n $noun${if (n == 1) "" else "s"}"

    /** For calculated values (estimated 1RM): one decimal at most. */
    fun weightRounded(kg: Double, unit: WeightUnit): String = "${formatWeight(Math.round(unit.fromKg(kg) * 10) / 10.0)} ${unit.label}"

    fun weight(kg: Double, unit: WeightUnit): String = "${formatWeight(unit.fromKg(kg))} ${unit.label}"
    fun volume(kg: Double, unit: WeightUnit): String {
        val v = unit.fromKg(kg)
        return when {
            v >= 1_000_000 -> "${formatWeight(Math.round(v / 100_000) / 10.0)}M ${unit.label}"
            v >= 10_000 -> "${formatWeight(Math.round(v / 100) / 10.0)}k ${unit.label}"
            else -> "${formatWeight(Math.round(v).toDouble())} ${unit.label}"
        }
    }
    fun duration(ms: Long): String = formatDuration(ms / 1000)
    fun durationShort(ms: Long): String {
        val m = ms / 60_000
        return if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m"
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text, modifier.padding(top = 20.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
    )
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, sub: String? = null, onClick: (() -> Unit)? = null) {
    AppCard(
        if (onClick != null) modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick) else modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FitText(value, MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
            if (sub != null) Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** One line of text that shrinks until it fits its width, so a long value is never cut off. */
@Composable
fun FitText(text: String, style: TextStyle, modifier: Modifier = Modifier, minSize: TextUnit = 11.sp) {
    var size by remember(style.fontSize) { mutableStateOf(style.fontSize) }
    Text(
        text, modifier, style = style.copy(fontSize = size), maxLines = 1, softWrap = false,
        onTextLayout = { if (it.didOverflowWidth && size > minSize) size = (size.value * 0.92f).sp },
    )
}

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(
        modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.outline)
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (action != null) { Spacer(Modifier.size(4.dp)); action() }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = { onConfirm(); onDismiss() }) {
                Text(confirmLabel, color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun TextInputDialog(
    title: String,
    initial: String,
    label: String,
    confirmLabel: String = "Save",
    singleLine: Boolean = true,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(text, { text = it }, label = { Text(label) }, singleLine = singleLine, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton(onClick = { onConfirm(text.trim()); onDismiss() }, enabled = text.isNotBlank() || !singleLine) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** "Chest, Triceps" style summary of the muscles an exercise works (primary first). */
fun ExerciseEntity.muscleSummary(max: Int = 3): String =
    (primaryMuscles + secondaryMuscles).distinct().take(max).joinToString(" · ") { it.label }.ifBlank { "No muscles set" }

/** The movement of an exercise as a small still picture, so two versions of the same name can be told apart at a glance. */
@Composable
fun ExerciseThumb(exercise: ExerciseEntity, modifier: Modifier = Modifier, size: Dp = 52.dp) {
    val anim = remember(exercise.animationKey, exercise.demoSpec) {
        DemoBuilder.resolveAnims(exercise).firstOrNull() ?: FigureAnimations.get(exercise.animationKey)
    }
    val isStretch = remember(exercise.id, exercise.name, exercise.animationKey) {
        exercise.id == "stretching" ||
            "stretch" in exercise.name.lowercase() ||
            FigureAnimations.isStretchAnimation(exercise.animationKey)
    }
    Box(
        modifier.size(size).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        if (anim != null) ExerciseStill(
            anim = anim,
            modifier = Modifier.fillMaxSize().padding(2.dp),
            primaryMuscles = exercise.primaryMuscles,
            secondaryMuscles = exercise.secondaryMuscles,
            isStretch = isStretch,
        )
        else Icon(Icons.Filled.FitnessCenter, null, Modifier.size(size / 2.4f), tint = MaterialTheme.colorScheme.outline)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExerciseRow(
    exercise: ExerciseEntity,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLongClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading?.invoke()
        ExerciseThumb(exercise)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(exercise.displayName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (exercise.isFavorite) Icon(Icons.Filled.Star, "Favourite", Modifier.padding(start = 4.dp).size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
            }
            Text(
                "${exercise.equipmentLabel} · ${exercise.muscleSummary()}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        trailing?.invoke()
    }
}

@Composable
fun CenteredProgress() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        androidx.compose.material3.CircularProgressIndicator()
    }
}

/** Shared leading icon for [SetType] dropdown menu items so set-type pickers stay visually consistent. */
@Composable
fun SetTypeMenuItemIcon(type: SetType) {
    val (icon, tint) = when (type) {
        SetType.WARMUP -> Icons.Filled.LocalFireDepartment to MaterialTheme.colorScheme.tertiary
        SetType.NORMAL -> Icons.Filled.FitnessCenter to MaterialTheme.colorScheme.onSurface
        SetType.DROP -> Icons.Filled.ArrowDownward to MaterialTheme.colorScheme.secondary
        SetType.FAILURE -> Icons.Filled.Bolt to MaterialTheme.colorScheme.error
    }
    Icon(icon, null, tint = tint)
}
