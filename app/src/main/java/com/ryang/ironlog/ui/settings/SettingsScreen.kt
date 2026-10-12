package com.ryang.ironlog.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.ryang.ironlog.data.WeightUnit
import com.ryang.ironlog.data.settings.AppSettings
import com.ryang.ironlog.data.settings.BackupSettings
import com.ryang.ironlog.data.settings.BackupTarget
import com.ryang.ironlog.data.settings.ThemeMode
import com.ryang.ironlog.ui.components.Fmt
import com.ryang.ironlog.ui.components.SectionTitle
import com.ryang.ironlog.ui.components.container
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onExercises: () -> Unit, onEquipment: () -> Unit, onData: () -> Unit, onBackup: () -> Unit, onAppearance: () -> Unit) {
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
