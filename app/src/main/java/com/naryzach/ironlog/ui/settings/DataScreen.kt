package com.naryzach.ironlog.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.naryzach.ironlog.data.io.RoutineImporter
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.io.ImportException
import com.naryzach.ironlog.data.io.ImportMode
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.ui.components.ConfirmDialog
import com.naryzach.ironlog.ui.components.SectionTitle
import com.naryzach.ironlog.ui.components.container
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataScreen(onBack: () -> Unit) {
    val c = container()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by c.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingImport by remember { mutableStateOf<Uri?>(null) }
    var showPasteRoutines by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    var confirmErase by remember { mutableStateOf(false) }
    val today = LocalDate.now().toString()

    fun export(uri: Uri?, what: String, write: suspend (java.io.OutputStream) -> Unit) {
        if (uri == null) return
        scope.launch {
            busy = true
            try {
                val out = context.contentResolver.openOutputStream(uri, "wt") ?: error("Couldn't open the file for writing")
                out.use { write(it) }
                message = "Export complete" to "Saved your $what."
            } catch (e: Exception) {
                message = "Export failed" to (e.message ?: e.javaClass.simpleName)
            }
            busy = false
        }
    }

    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { export(it, "data as JSON") { out -> c.dataManager.writeJson(out) } }
    val exportTemplates = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { export(it, "routines & programs") { out -> c.dataManager.writeTemplatesJson(out) } }
    val exportZip = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { export(it, "full backup") { out -> c.dataManager.writeBackupZip(out) } }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { export(it, "workout log as CSV") { out -> c.dataManager.writeCsv(out, settings.unit) } }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { pendingImport = it }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Import & export") },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())

            Text("Export", style = MaterialTheme.typography.titleMedium)
            ExportCard("Full backup (.zip)", "Everything - workouts, routines, custom & modified programs, custom exercises, your GIFs/videos and settings. Best for moving to a new phone.") {
                exportZip.launch("ironlog-backup-$today.zip")
            }
            ExportCard("Data as JSON", "Workouts, routines, custom & modified programs, and custom exercises in an open, readable format (no media files).") {
                exportJson.launch("ironlog-data-$today.json")
            }
            ExportCard("Routines & programs (.json)", "Custom routines, custom programs, and modified stock programs — share or move templates without workout logs.") {
                exportTemplates.launch("ironlog-templates-$today.json")
            }
            ExportCard("Workout log as CSV", "One row per set, in ${settings.unit.label}. Opens in Excel / Google Sheets and works for analysis in other tools.") {
                exportCsv.launch("ironlog-workouts-$today.csv")
            }

            SectionTitle("Import")
            Text(
                "Load a JSON export, a routines & programs file, a full-backup .zip, or a CSV workout log - including exports from other tracking apps.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = { importPicker.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Upload, null); Text("Choose a file to import", Modifier.padding(start = 8.dp))
            }
            OutlinedButton(onClick = { showPasteRoutines = true }, Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.ContentPaste, null)
                Text("Paste routine / program JSON", Modifier.padding(start = 8.dp))
            }
            OutlinedButton(
                onClick = {
                    clipboard.setText(AnnotatedString(RoutineImporter.CLAUDE_PROMPT))
                    message = "Prompt copied" to "Paste this prompt alongside screenshots of your routines into Claude, then copy Claude's JSON reply and tap \"Paste routine JSON\"."
                },
                Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.ContentCopy, null)
                Text("Copy AI screenshot-to-routine prompt", Modifier.padding(start = 8.dp))
            }

            SectionTitle("Danger zone")
            OutlinedButton(onClick = { confirmErase = true }, Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.DeleteForever, null, tint = MaterialTheme.colorScheme.error)
                Text("Erase all workout data", Modifier.padding(start = 8.dp), color = MaterialTheme.colorScheme.error)
            }
        }
    }

    pendingImport?.let { uri ->
        ImportDialog(
            defaultUnit = settings.unit,
            onDismiss = { pendingImport = null },
            onImport = { mode, unit ->
                pendingImport = null
                scope.launch {
                    busy = true
                    message = try {
                        val report = c.dataManager.importAny(
                            { context.contentResolver.openInputStream(uri) ?: throw ImportException("Couldn't open that file.") }, mode, unit,
                        )
                        "Import complete" to (report.summary + report.warnings.joinToString("") { "\n\n$it" })
                    } catch (e: ImportException) {
                        "Couldn't import" to (e.message ?: "Unknown problem")
                    } catch (e: Exception) {
                        "Couldn't import" to "Something went wrong reading that file: ${e.message ?: e.javaClass.simpleName}"
                    }
                    busy = false
                }
            },
        )
    }
    message?.let { (title, body) ->
        AlertDialog(onDismissRequest = { message = null }, title = { Text(title) }, text = { Text(body) }, confirmButton = { TextButton({ message = null }) { Text("OK") } })
    }
    if (showPasteRoutines) {
        PasteRoutinesDialog(
            defaultUnit = settings.unit,
            onDismiss = { showPasteRoutines = false },
            onImport = { raw, unit ->
                showPasteRoutines = false
                scope.launch {
                    busy = true
                    message = try {
                        val report = c.dataManager.importText(raw, ImportMode.MERGE, unit)
                        "Import complete" to (report.summary + report.warnings.joinToString("") { "\n\n$it" })
                    } catch (e: Exception) {
                        "Import failed" to (e.message ?: "Unknown error")
                    }
                    busy = false
                }
            },
        )
    }
    if (confirmErase) {
        ConfirmDialog(
            "Erase all workout data?",
            "This permanently deletes every workout, routine, custom exercise and attached media on this phone. Cloud/NAS backups are not touched. Export a backup first if you might want this back.",
            "Erase everything", { scope.launch { c.dataManager.eraseAll(); message = "Done" to "All workout data was erased." } }, { confirmErase = false },
            destructive = true,
        )
    }
}

@Composable
private fun ExportCard(title: String, body: String, onClick: () -> Unit) {
    androidx.compose.material3.Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Filled.Download, null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ImportDialog(defaultUnit: WeightUnit, onDismiss: () -> Unit, onImport: (ImportMode, WeightUnit) -> Unit) {
    var mode by remember { mutableStateOf(ImportMode.MERGE) }
    var unit by remember { mutableStateOf(defaultUnit) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import options") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("If this is an IronLog file:", style = MaterialTheme.typography.labelLarge)
                OptionRow(mode == ImportMode.MERGE, "Merge with what's here (safe)") { mode = ImportMode.MERGE }
                OptionRow(mode == ImportMode.REPLACE, "Replace everything (restore a backup)") { mode = ImportMode.REPLACE }
                Text("If this is a CSV, its weights are in:", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp))
                OptionRow(unit == WeightUnit.KG, "Kilograms") { unit = WeightUnit.KG }
                OptionRow(unit == WeightUnit.LB, "Pounds") { unit = WeightUnit.LB }
                if (mode == ImportMode.REPLACE) Text(
                    "Replace deletes your current workouts, routines, custom/modified programs and custom exercises first.",
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = { TextButton({ onImport(mode, unit) }) { Text("Import") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun OptionRow(selected: Boolean, label: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, onClick)
        Text(label)
    }
}

@Composable
private fun PasteRoutinesDialog(
    defaultUnit: WeightUnit,
    onDismiss: () -> Unit,
    onImport: (String, WeightUnit) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf(defaultUnit) }
    val clipboard = LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Paste routine / program JSON") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Paste JSON from an exported Routines & Programs file or Claude routine screenshots (supports routines, programs, arrays, or {\"routines\": [...]}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Routine or program JSON") },
                    minLines = 5,
                    maxLines = 9,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(
                    onClick = { clipboard.getText()?.text?.let { text = it } },
                    Modifier.align(Alignment.End),
                ) { Text("Paste from clipboard") }
                Text("Default weight unit (if omitted in JSON)", style = MaterialTheme.typography.labelLarge)
                OptionRow(unit == WeightUnit.KG, "Kilograms (kg)") { unit = WeightUnit.KG }
                OptionRow(unit == WeightUnit.LB, "Pounds (lb)") { unit = WeightUnit.LB }
            }
        },
        confirmButton = {
            TextButton(onClick = { onImport(text, unit) }, enabled = text.isNotBlank()) {
                Text("Import routines")
            }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}
