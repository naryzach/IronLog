package com.naryzach.ironlog.ui.settings

import android.content.Intent
import android.provider.Settings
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WorkoutSettingsScreen(onBack: () -> Unit) {
    val c = container()
    val settings by c.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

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
                if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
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
}
