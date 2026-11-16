package com.naryzach.ironlog.ui.exercises

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.Muscle
import com.naryzach.ironlog.data.MuscleGroup
import com.naryzach.ironlog.data.TrackType
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.ui.body.MuscleMap
import com.naryzach.ironlog.ui.components.AppCard
import com.naryzach.ironlog.ui.components.CenteredProgress
import com.naryzach.ironlog.ui.components.SectionTitle
import com.naryzach.ironlog.ui.components.UserMedia
import com.naryzach.ironlog.ui.components.container
import com.naryzach.ironlog.ui.figure.DemoBuilder
import kotlinx.coroutines.launch

private val fieldDisplayLabels = mapOf(
    "name" to "Name",
    "equipment" to "Equipment",
    "trackType" to "Track type",
    "primaryMuscles" to "Primary muscles",
    "secondaryMuscles" to "Secondary muscles",
    "animationKey" to "Demo",
    "demoSpec" to "Demo",
    "instructions" to "Instructions",
    "tips" to "Tips",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExerciseEditScreen(exerciseId: String?, onBack: () -> Unit, onSaved: (String) -> Unit) {
    val c = container()
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf(exerciseId == null) }
    var original by remember { mutableStateOf<ExerciseEntity?>(null) }
    var builtInBaseline by remember { mutableStateOf<ExerciseEntity?>(null) }

    var name by rememberSaveable { mutableStateOf("") }
    var equipment by rememberSaveable { mutableStateOf(Equipment.BARBELL) }
    var track by rememberSaveable { mutableStateOf(TrackType.WEIGHT_REPS) }
    var primary by rememberSaveable { mutableStateOf(listOf<Muscle>()) }
    var secondary by rememberSaveable { mutableStateOf(listOf<Muscle>()) }
    var instructions by rememberSaveable { mutableStateOf("") }
    var tips by rememberSaveable { mutableStateOf("") }
    var animKey by rememberSaveable { mutableStateOf<String?>(null) }
    var demoSpecJson by rememberSaveable { mutableStateOf<String?>(null) }
    var media by rememberSaveable { mutableStateOf<String?>(null) }
    var mediaUrl by rememberSaveable { mutableStateOf("") }
    var mediaError by remember { mutableStateOf<String?>(null) }
    var detailsExpanded by rememberSaveable(exerciseId) { mutableStateOf(false) }
    var showDemoBuilder by remember { mutableStateOf(false) }

    LaunchedEffect(exerciseId) {
        if (exerciseId != null) {
            c.exercises.get(exerciseId)?.let { e ->
                original = e
                name = e.name
                equipment = e.equipment
                track = e.trackType
                primary = e.primaryMuscles
                secondary = e.secondaryMuscles
                instructions = e.instructions
                tips = e.tips
                animKey = e.animationKey
                demoSpecJson = e.demoSpec
                media = e.mediaUri
                mediaUrl = e.mediaUri?.takeIf { it.startsWith("http") }.orEmpty()
                if (e.isBuiltIn) {
                    builtInBaseline = c.exercises.builtInDefault(e.id) ?: e
                    if (e.isModified) detailsExpanded = true
                }
            }
            loaded = true
        }
    }
    val builtIn = original?.isBuiltIn == true

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            try {
                val old = media
                media = c.exercises.importMedia(uri)
                mediaUrl = ""
                mediaError = null
                if (old != original?.mediaUri) c.exercises.discardMedia(old)
            } catch (e: Exception) {
                mediaError = "Couldn't read that file: ${e.message}"
            }
        }
    }

    if (!loaded) { CenteredProgress(); return }

    fun candidateEntity(id: String): ExerciseEntity =
        (original ?: ExerciseEntity(id = id, name = "", equipment = equipment)).copy(
            name = name.trim(),
            equipment = equipment,
            trackType = track,
            primaryMuscles = primary,
            secondaryMuscles = secondary,
            instructions = instructions.trim(),
            tips = tips.trim(),
            animationKey = animKey,
            demoSpec = demoSpecJson,
            mediaUri = media,
        )

    val liveModifiedFields = remember(builtIn, builtInBaseline, original, name, equipment, track, primary, secondary, instructions, tips, animKey, demoSpecJson) {
        if (!builtIn) emptySet()
        else {
            val baseline = builtInBaseline ?: original
            if (baseline == null) emptySet()
            else c.exercises.diffModifiedFields(candidateEntity(baseline.id), baseline)
        }
    }

    fun save() {
        scope.launch {
            val id = original?.id ?: c.exercises.newId()
            val candidate = candidateEntity(id)
            val entity = if (builtIn) {
                val baseline = builtInBaseline ?: original!!
                val diff = c.exercises.diffModifiedFields(candidate, baseline)
                candidate.copy(
                    isBuiltIn = true,
                    isModified = diff.isNotEmpty(),
                    modifiedFields = diff.joinToString(","),
                )
            } else {
                candidate
            }
            if (original?.mediaUri != media) c.exercises.discardMedia(original?.mediaUri)
            c.exercises.save(entity)
            onSaved(id)
        }
    }

    @Composable
    fun DetailsEditorFields() {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                name, { name = it },
                label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            EnumDropdown("Equipment", equipment, Equipment.entries, { it.label }) { equipment = it }
            EnumDropdown("What you record", track, TrackType.entries, { it.label }) { track = it }

            SectionTitle("Primary muscles")
            MusclePicker(primary) { m ->
                primary = if (m in primary) primary - m else primary + m
                secondary = secondary - m
            }
            SectionTitle("Secondary muscles")
            MusclePicker(secondary) { m ->
                secondary = if (m in secondary) secondary - m else secondary + m
                primary = primary - m
            }
            MuscleMap(
                Modifier.fillMaxWidth(0.6f).align(Alignment.CenterHorizontally),
                primary.toSet(),
                secondary.toSet(),
                showLabels = false,
            )

            SectionTitle("Cartoon demo")
            DemoBuilderSummaryCard(
                exerciseName = name,
                equipment = equipment,
                animKey = animKey,
                demoSpecJson = demoSpecJson,
                primaryMuscles = primary,
                secondaryMuscles = secondary,
                onOpenBuilder = { showDemoBuilder = true },
                onClear = { animKey = null; demoSpecJson = null },
            )

            OutlinedTextField(
                instructions, { instructions = it },
                label = { Text("Instructions (one step per line)") },
                modifier = Modifier.fillMaxWidth(), minLines = 3,
            )
            OutlinedTextField(
                tips, { tips = it },
                label = { Text("Tips (optional)") },
                modifier = Modifier.fillMaxWidth(), minLines = 2,
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (exerciseId == null) "New exercise" else "Edit exercise") },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = { TextButton(onClick = ::save, enabled = name.isNotBlank()) { Text("Save") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!builtIn) {
                DetailsEditorFields()
            }

            SectionTitle("Your own GIF / video")
            Text(
                "Attach a short GIF, image or video from your phone (it is copied into the app and included in backups), or paste a link.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val current = media
            if (current != null) {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.fillMaxWidth().aspectRatio(1.4f)) {
                    UserMedia(current, Modifier.fillMaxWidth().padding(8.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { picker.launch(arrayOf("image/*", "video/*")) }) {
                    Icon(Icons.Filled.AttachFile, null); Text("Choose file", Modifier.padding(start = 6.dp))
                }
                if (current != null) OutlinedButton(onClick = {
                    if (current != original?.mediaUri) c.exercises.discardMedia(current)
                    media = null; mediaUrl = ""
                }) { Icon(Icons.Filled.Delete, null); Text("Remove", Modifier.padding(start = 6.dp)) }
            }
            OutlinedTextField(
                mediaUrl, { mediaUrl = it; if (it.startsWith("http")) media = it.trim() else if (it.isBlank() && media?.startsWith("http") == true) media = null },
                label = { Text("...or paste a GIF / video link") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            mediaError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

            if (builtIn) {
                val editedLabels = liveModifiedFields.mapNotNull { fieldDisplayLabels[it] }.distinct()
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { detailsExpanded = !detailsExpanded }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Edit built-in details", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (editedLabels.isNotEmpty()) "Edited: ${editedLabels.joinToString(", ")}"
                                    else "Tap to customize name, equipment, muscles, demo & steps",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (editedLabels.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(if (detailsExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, "Toggle built-in details")
                        }
                        AnimatedVisibility(visible = detailsExpanded) {
                            Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                DetailsEditorFields()
                                if (editedLabels.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = {
                                            builtInBaseline?.let { b ->
                                                name = b.name
                                                equipment = b.equipment
                                                track = b.trackType
                                                primary = b.primaryMuscles
                                                secondary = b.secondaryMuscles
                                                instructions = b.instructions
                                                tips = b.tips
                                                animKey = b.animationKey
                                                demoSpecJson = b.demoSpec
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(Icons.Filled.Restore, null)
                                        Text("Reset details to built-in default", Modifier.padding(start = 6.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Button(onClick = ::save, enabled = name.isNotBlank(), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Save exercise") }
        }
    }

    if (showDemoBuilder) {
        val currentPreview = candidateEntity(original?.id ?: "__new__")
        val initialSpec = remember(animKey, demoSpecJson, name, equipment, primary) {
            DemoBuilder.specForExercise(currentPreview)
        }
        DemoBuilderSheet(
            initialSpec = initialSpec,
            fallbackKey = animKey,
            primaryMuscles = primary,
            secondaryMuscles = secondary,
            onApply = { newKey, newSpec ->
                animKey = newKey
                demoSpecJson = newSpec.encode()
            },
            onClear = {
                animKey = null
                demoSpecJson = null
            },
            onDismiss = { showDemoBuilder = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> EnumDropdown(label: String, value: T, options: List<T>, text: (T) -> String, onSelect: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded, { expanded = it }) {
        OutlinedTextField(
            value = text(value), onValueChange = {}, readOnly = true, label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded, { expanded = false }) {
            options.forEach { o -> DropdownMenuItem(text = { Text(text(o)) }, onClick = { onSelect(o); expanded = false }) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MusclePicker(selected: List<Muscle>, onToggle: (Muscle) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        MuscleGroup.entries.forEach { group ->
            Text(group.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Muscle.entries.filter { it.group == group }.forEach { m ->
                    FilterChip(selected = m in selected, onClick = { onToggle(m) }, label = { Text(m.label) })
                }
            }
        }
    }
}
