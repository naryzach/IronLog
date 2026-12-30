package com.naryzach.ironlog.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import com.naryzach.ironlog.domain.StepSizes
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.domain.OneRmFormula
import com.naryzach.ironlog.ui.components.Fmt
import com.naryzach.ironlog.ui.components.SectionTitle
import com.naryzach.ironlog.ui.components.container
import kotlinx.coroutines.launch

@Composable
private fun StepRow(title: String, steps: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(steps) },
        trailingContent = { Text("Edit", color = MaterialTheme.colorScheme.primary) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

/** Up to three step sizes, the first being the one the +/- buttons start on. */
@Composable
private fun StepsDialog(
    title: String,
    initial: List<String>,
    decimal: Boolean,
    onDismiss: () -> Unit,
    onReset: () -> Unit,
    onSave: (List<String>) -> Unit,
) {
    val fields = remember { mutableStateListOf(*Array(StepSizes.MAX_STEPS) { initial.getOrElse(it) { "" } }) }
    fun parsed(text: String): Double? = text.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
    val firstOk = parsed(fields[0]) != null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "The + and - buttons use the first step. Leave the others empty if you only want one.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                fields.forEachIndexed { i, text ->
                    OutlinedTextField(
                        value = text,
                        onValueChange = { v -> fields[i] = v.filter { ch -> ch.isDigit() || (decimal && (ch == '.' || ch == ',')) } },
                        label = { Text(if (i == 0) "Step 1 (to start with)" else "Step ${i + 1}") },
                        singleLine = true,
                        isError = (i == 0 && !firstOk) || (text.isNotBlank() && parsed(text) == null),
                        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
                    )
                }
            }
        },
        confirmButton = { TextButton({ onSave(fields.toList()) }, enabled = firstOk) { Text("Save") } },
        dismissButton = {
            Row {
                TextButton(onReset) { Text("Defaults") }
                TextButton(onDismiss) { Text("Cancel") }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WorkoutSettingsScreen(onBack: () -> Unit) {
    val c = container()
    val settings by c.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var editingSteps by remember { mutableStateOf<String?>(null) }

    editingSteps?.let { which ->
        val weight = which == "weight"
        StepsDialog(
            title = if (weight) "Weight steps (${settings.unit.label})" else "Seconds steps",
            initial = if (weight) settings.weightSteps.map { StepSizes.label(it) } else settings.secondSteps.map { "$it" },
            decimal = weight,
            onDismiss = { editingSteps = null },
            onReset = {
                // nothing typed cleans up to the defaults
                scope.launch { if (weight) c.settings.setWeightSteps(settings.unit, emptyList()) else c.settings.setSecondSteps(emptyList()) }
                editingSteps = null
            },
            onSave = { typed ->
                scope.launch {
                    if (weight) c.settings.setWeightSteps(settings.unit, typed.map { it.replace(',', '.').toDoubleOrNull() })
                    else c.settings.setSecondSteps(typed.map { it.toIntOrNull() })
                }
                editingSteps = null
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Workout & logging") },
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
            SectionTitle("Units & 1RM", Modifier.padding(horizontal = 16.dp))
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Weight unit", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    WeightUnit.entries.forEachIndexed { i, u ->
                        SegmentedButton(
                            settings.unit == u,
                            { scope.launch { c.settings.setUnit(u) } },
                            SegmentedButtonDefaults.itemShape(i, WeightUnit.entries.size),
                        ) {
                            Text(if (u == WeightUnit.KG) "Kilograms (kg)" else "Pounds (lb)")
                        }
                    }
                }
                Text(
                    "Your logged weights are stored in kilograms, so switching units never changes your history.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Text("1RM formula", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OneRmFormula.entries.forEach { f ->
                        FilterChip(
                            selected = settings.oneRmFormula == f,
                            onClick = { scope.launch { c.settings.setOneRmFormula(f) } },
                            label = { Text(f.label) },
                        )
                    }
                }
                Text(
                    "${settings.oneRmFormula.label}: 1RM = ${settings.oneRmFormula.formulaText} (used for sets of 15 reps or fewer).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Default rest timer", fontWeight = FontWeight.Medium)
                        Text(Fmt.duration(settings.defaultRestSeconds * 1000L), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton({ scope.launch { c.settings.setRestSeconds(settings.defaultRestSeconds - 15) } }) {
                        Icon(Icons.Filled.Remove, "Shorter")
                    }
                    IconButton({ scope.launch { c.settings.setRestSeconds(settings.defaultRestSeconds + 15) } }) {
                        Icon(Icons.Filled.Add, "Longer")
                    }
                }
            }

            SectionTitle("During a workout", Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            SwitchRow(
                "Focus mode while logging",
                settings.focusMode,
                "Logs one set at a time with big controls and a rest countdown that moves you on to the next set.",
            ) { scope.launch { c.settings.setFocusMode(it) } }
            SwitchRow(
                "Previous from the same workout",
                settings.previousFromSameWorkout,
                "Takes Previous values from the last time you did this same routine or workout name, falling back to any session.",
            ) { scope.launch { c.settings.setPreviousFromSameWorkout(it) } }
            SwitchRow("Start rest timer when a set is done", settings.autoStartRest) {
                scope.launch { c.settings.setAutoStartRest(it) }
            }
            SwitchRow("Keep screen on during a workout", settings.keepScreenOn) {
                scope.launch { c.settings.setKeepScreenOn(it) }
            }
            SwitchRow(
                "Pin duration, volume and sets to the top",
                settings.pinWorkoutStats,
                "Stays in view as you scroll through a workout (you can also long press them to pin or unpin).",
            ) { scope.launch { c.settings.setPinWorkoutStats(it) } }
            SwitchRow(
                "Confirm finishing workout",
                settings.confirmFinishWorkout,
                "Shows a confirmation dialog before completing a workout.",
            ) { scope.launch { c.settings.setConfirmFinishWorkout(it) } }

            SectionTitle("Plus and minus buttons", Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            StepRow("Weight steps (${settings.unit.label})", settings.weightSteps.joinToString("  ·  ") { StepSizes.label(it) }) { editingSteps = "weight" }
            StepRow("Seconds steps (timed sets)", settings.secondSteps.joinToString("  ·  ")) { editingSteps = "seconds" }
            Text(
                "Focus mode and the watch change a number by the first size. Tap the small step label under the number " +
                    "(like ±5) to move to the next, finer one. Typing an exact number is always one tap on the number.",
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            SectionTitle("Notifications", Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            SwitchRow(
                "Notification during a workout",
                settings.workoutNotification,
                "Keeps a persistent notification with a shortcut back to the workout and a Complete set action.",
            ) { scope.launch { c.settings.setWorkoutNotification(it) } }
            if (settings.workoutNotification) {
                SwitchRow("Show rest time in the notification", settings.notificationRest) {
                    scope.launch { c.settings.setNotificationRest(it) }
                }
            }
            SwitchRow(
                "Remind if workout is left running",
                settings.staleWorkoutReminder,
                "Sends a notification if an active workout hasn't been touched for a while so you don't forget to finish it.",
            ) { scope.launch { c.settings.setStaleWorkoutReminder(it) } }
            if (settings.staleWorkoutReminder) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Remind after inactivity", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(
                            30 to "30 min",
                            45 to "45 min",
                            60 to "1 hr",
                            90 to "1.5 hr",
                            120 to "2 hr",
                            180 to "3 hr",
                        ).forEach { (mins, label) ->
                            FilterChip(
                                selected = settings.staleWorkoutMinutes == mins,
                                onClick = { scope.launch { c.settings.setStaleWorkoutMinutes(mins) } },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }
            if ((settings.workoutNotification || settings.staleWorkoutReminder) && !NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                Text(
                    "Notifications are turned off for IronLog in your phone's settings, so nothing will show.",
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                TextButton(
                    {
                        context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    },
                    Modifier.padding(horizontal = 8.dp),
                ) { Text("Open notification settings") }
            }
        }
    }
}
