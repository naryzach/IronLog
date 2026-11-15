package com.naryzach.ironlog.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.material3.TextButton
import androidx.core.app.NotificationManagerCompat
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.data.settings.BackupSettings
import com.naryzach.ironlog.data.settings.BackupTarget
import com.naryzach.ironlog.domain.OneRmFormula
import com.naryzach.ironlog.ui.components.Fmt
import com.naryzach.ironlog.ui.components.SectionTitle
import com.naryzach.ironlog.ui.components.container
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onExercises: () -> Unit,
    onEquipment: () -> Unit,
    onData: () -> Unit,
    onBackup: () -> Unit,
    onAppearance: () -> Unit,
    onPrograms: () -> Unit = {},
) {
    val c = container()
    val settings by c.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val backup by c.settings.backup.collectAsStateWithLifecycle(initialValue = BackupSettings())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty() }

    Scaffold(topBar = { TopAppBar(title = { Text("More") }) }) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(bottom = 96.dp)) {
            SectionTitle("Library", Modifier.padding(horizontal = 16.dp))
            NavRow(Icons.Filled.FitnessCenter, "Exercises", "Browse, search and create exercises; attach your own GIFs", onExercises)
            NavRow(
                Icons.Filled.AutoAwesome,
                "Preset programs",
                if (settings.enabledPrograms.isEmpty()) "Starting Strength, GZCLP, Texas Method & 5/3/1 (none enabled)"
                else "${settings.enabledPrograms.size} program${if (settings.enabledPrograms.size == 1) "" else "s"} enabled · Training Maxes",
                onPrograms,
            )

            SectionTitle("Training", Modifier.padding(horizontal = 16.dp))
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Weight unit", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    WeightUnit.entries.forEachIndexed { i, u ->
                        SegmentedButton(settings.unit == u, { scope.launch { c.settings.setUnit(u) } }, SegmentedButtonDefaults.itemShape(i, WeightUnit.entries.size)) {
                            Text(if (u == WeightUnit.KG) "Kilograms (kg)" else "Pounds (lb)")
                        }
                    }
                }
                Text(
                    "Your logged weights are stored in kilograms, so switching units never changes your history.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Default rest timer", fontWeight = FontWeight.Medium)
                        Text(Fmt.duration(settings.defaultRestSeconds * 1000L), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton({ scope.launch { c.settings.setRestSeconds(settings.defaultRestSeconds - 15) } }) { Icon(Icons.Filled.Remove, "Shorter") }
                    IconButton({ scope.launch { c.settings.setRestSeconds(settings.defaultRestSeconds + 15) } }) { Icon(Icons.Filled.Add, "Longer") }
                }
            }
            SwitchRow("Focus mode while logging", settings.focusMode) { scope.launch { c.settings.setFocusMode(it) } }
            Text(
                "Logs one set at a time with big controls and a rest countdown that moves you on to the next set. You can also flip it from inside a workout.",
                Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SwitchRow("Previous from the same workout", settings.previousFromSameWorkout) { scope.launch { c.settings.setPreviousFromSameWorkout(it) } }
            Text(
                "The Previous column (and the suggested weight and reps) come from the last time you did this same workout - the same routine or name, like Chest day - instead of the last time you did the exercise in any workout. If you have never done the exercise in that workout, it falls back to its most recent time.",
                Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SwitchRow("Start rest timer when a set is done", settings.autoStartRest) { scope.launch { c.settings.setAutoStartRest(it) } }
            SwitchRow("Keep screen on during a workout", settings.keepScreenOn) { scope.launch { c.settings.setKeepScreenOn(it) } }
            SwitchRow("Pin duration, volume and sets to the top", settings.pinWorkoutStats) { scope.launch { c.settings.setPinWorkoutStats(it) } }
            Text(
                "They stay in view as you scroll through a workout. You can also long press them in a workout to pin or unpin.",
                Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SwitchRow("Confirm finishing workout", settings.confirmFinishWorkout) { scope.launch { c.settings.setConfirmFinishWorkout(it) } }
            Text(
                "Shows a confirmation dialog before completing a workout.",
                Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SwitchRow("Use same timeframe for all exercises", settings.unifiedExerciseTimeframe) { scope.launch { c.settings.setUnifiedExerciseTimeframe(it) } }
            Text(
                "When on, choosing a timeframe (like 3 months) on one exercise applies to all exercises. When off, each exercise remembers its own timeframe.",
                Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SwitchRow("Count secondary muscles at 0.5× sets", settings.countSecondaryMusclesHalf) {
                scope.launch { c.settings.setCountSecondaryMusclesHalf(it) }
            }
            Text(
                "For weekly MEV / MAV / MRV tracking: counts secondary muscles as 0.5 sets (fractional hypertrophy volume) when on, or only direct primary sets (1.0) when off.",
                Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SwitchRow("Notification during a workout", settings.workoutNotification) { scope.launch { c.settings.setWorkoutNotification(it) } }
            Text(
                "Stays in your notifications while a workout is going: tap it to get back to the workout, or use Complete set to log the next set (with last time's numbers) without opening the app.",
                Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (settings.workoutNotification) SwitchRow("Show rest time in the notification", settings.notificationRest) { scope.launch { c.settings.setNotificationRest(it) } }
            if (settings.workoutNotification && !NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                Text(
                    "Notifications are turned off for IronLog in your phone's settings, so nothing will show.",
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                )
                TextButton({
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }, Modifier.padding(horizontal = 8.dp)) { Text("Open notification settings") }
            }

            SectionTitle("Equipment & data", Modifier.padding(horizontal = 16.dp))
            NavRow(Icons.Filled.Tune, "Bars & plates", "Bar weights and the plates you own - used to show how to load a weight", onEquipment)
            NavRow(Icons.Filled.SwapVert, "Import & export", "JSON, CSV and full backups", onData)
            NavRow(
                Icons.Filled.CloudUpload, "Backup to cloud or NAS",
                when {
                    backup.target == BackupTarget.NONE -> "Not set up"
                    backup.lastBackupAt == 0L -> "${backup.target.label} - no backup yet"
                    else -> "${backup.target.label} - last ${Fmt.relativeDay(backup.lastBackupAt)} ${Fmt.time(backup.lastBackupAt)}" + if (backup.lastBackupOk) "" else " (failed)"
                },
                onBackup,
            )

            SectionTitle("Look", Modifier.padding(horizontal = 16.dp))
            NavRow(Icons.Filled.Palette, "Appearance & colors", "${settings.theme.label} theme, ${settings.background.label.lowercase()} background, your accent and muscle colors", onAppearance)
            Text(
                "IronLog $version",
                Modifier.padding(16.dp).padding(top = 8.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline,
            )
        }
    }
}

@Composable
fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        trailingContent = { Switch(checked, onChange) },
        modifier = Modifier.clickable { onChange(!checked) },
    )
}

@Composable
fun NavRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    ListItem(
        leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) },
        headlineContent = { Text(title, fontWeight = FontWeight.Medium) },
        supportingContent = { Text(subtitle) },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) },
        modifier = Modifier.clickable(onClick = onClick),
    )
    HorizontalDivider(Modifier.padding(start = 72.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
}
