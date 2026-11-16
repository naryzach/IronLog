package com.naryzach.ironlog.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.data.settings.BackupSettings
import com.naryzach.ironlog.data.settings.BackupTarget
import com.naryzach.ironlog.ui.components.Fmt
import com.naryzach.ironlog.ui.components.SectionTitle
import com.naryzach.ironlog.ui.components.container

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onExercises: () -> Unit,
    onEquipment: () -> Unit,
    onData: () -> Unit,
    onBackup: () -> Unit,
    onAppearance: () -> Unit,
    onPrograms: () -> Unit = {},
    onWorkoutSettings: () -> Unit = {},
    onStatsSettings: () -> Unit = {},
) {
    val c = container()
    val settings by c.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val backup by c.settings.backup.collectAsStateWithLifecycle(initialValue = BackupSettings())
    val context = LocalContext.current
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty() }

    Scaffold(topBar = { TopAppBar(title = { Text("More") }) }) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(bottom = 96.dp)) {
            SectionTitle("Library & programs", Modifier.padding(horizontal = 16.dp))
            NavRow(Icons.Filled.FitnessCenter, "Exercises", "Browse, search and create exercises; attach your own GIFs", onExercises)
            NavRow(
                Icons.Filled.AutoAwesome,
                "Preset programs",
                settings.activeProgramInfo?.let { "${it.fullLabel} · Active" }
                    ?: "None active · GZCLP, 5/3/1, StrongLifts, Madcow & more",
                onPrograms,
            )

            SectionTitle("Training & stats", Modifier.padding(horizontal = 16.dp))
            NavRow(
                Icons.Filled.PlayCircleOutline,
                "Workout & logging",
                buildString {
                    append("${settings.unit.label} · ${settings.oneRmFormula.label} · Rest ${Fmt.duration(settings.defaultRestSeconds * 1000L)}")
                    if (settings.focusMode) append(" · Focus mode")
                },
                onWorkoutSettings,
            )
            NavRow(
                Icons.AutoMirrored.Filled.ShowChart,
                "Stats & volume tracking",
                buildString {
                    append(
                        if (settings.volumeLandmarksEnabled) {
                            "MEV / MAV / MRV (${if (settings.countSecondaryMusclesHalf) "direct + 0.5× sec" else "direct only"})"
                        } else {
                            "Classic set tracker"
                        },
                    )
                    if (settings.unifiedExerciseTimeframe) append(" · Shared timeframe")
                },
                onStatsSettings,
            )

            SectionTitle("Equipment & data", Modifier.padding(horizontal = 16.dp))
            NavRow(Icons.Filled.Tune, "Bars & plates", "Bar weights and the plates you own - used to show how to load a weight", onEquipment)
            NavRow(Icons.Filled.SwapVert, "Import & export", "JSON, routines, CSV and full backups", onData)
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
fun SwitchRow(title: String, checked: Boolean, subtitle: String? = null, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = subtitle?.let { { Text(it) } },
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
