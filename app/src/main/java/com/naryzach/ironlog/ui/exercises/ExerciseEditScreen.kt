package com.naryzach.ironlog.ui.exercises

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.Muscle
import com.naryzach.ironlog.data.MuscleGroup
import com.naryzach.ironlog.data.TrackType
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.ui.body.MuscleMap
import com.naryzach.ironlog.ui.components.CenteredProgress
import com.naryzach.ironlog.ui.components.SectionTitle
import com.naryzach.ironlog.ui.components.UserMedia
import com.naryzach.ironlog.ui.components.container
import com.naryzach.ironlog.ui.figure.ExerciseFigure
import com.naryzach.ironlog.ui.figure.FigureAnimations
import kotlinx.coroutines.launch

private val animWords = mapOf("db" to "dumbbell", "kb" to "kettlebell", "tri" to "triceps", "ext" to "extension", "rdl" to "Romanian deadlift")

/** "db_bench_press" -> "Dumbbell bench press (side + front)" */
private fun animTitle(key: String): String {
    val title = key.split('_').joinToString(" ") { animWords[it] ?: it }.replaceFirstChar { it.uppercase() }
    return if (FigureAnimations.views(key).size > 1) "$title (side + front)" else title
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExerciseEditScreen(exerciseId: String?, onBack: () -> Unit, onSaved: (String) -> Unit) {
    val c = container()
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf(exerciseId == null) }
    var original by remember { mutableStateOf<ExerciseEntity?>(null) }

    var name by rememberSaveable { mutableStateOf("") }
    var equipment by rememberSaveable { mutableStateOf(Equipment.BARBELL) }
    var track by rememberSaveable { mutableStateOf(TrackType.WEIGHT_REPS) }
    var primary by rememberSaveable { mutableStateOf(listOf<Muscle>()) }
    var secondary by rememberSaveable { mutableStateOf(listOf<Muscle>()) }
    var instructions by rememberSaveable { mutableStateOf("") }
    var tips by rememberSaveable { mutableStateOf("") }
    var animKey by rememberSaveable { mutableStateOf<String?>(null) }
    var media by rememberSaveable { mutableStateOf<String?>(null) }
    var mediaUrl by rememberSaveable { mutableStateOf("") }
    var mediaError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(exerciseId) {
        if (exerciseId != null) {
            c.exercises.get(exerciseId)?.let { e ->
                original = e
                name = e.name; equipment = e.equipment; track = e.trackType
                primary = e.primaryMuscles; secondary = e.secondaryMuscles
                instructions = e.instructions; tips = e.tips; animKey = e.animationKey; media = e.mediaUri
                mediaUrl = e.mediaUri?.takeIf { it.startsWith("http") }.orEmpty()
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

    fun save() {
        scope.launch {
            val id = original?.id ?: c.exercises.newId()
            val entity = (original ?: ExerciseEntity(id = id, name = "", equipment = equipment)).copy(
                name = if (builtIn) original!!.name else name.trim(),
                equipment = if (builtIn) original!!.equipment else equipment,
                trackType = if (builtIn) original!!.trackType else track,
                primaryMuscles = if (builtIn) original!!.primaryMuscles else primary,
                secondaryMuscles = if (builtIn) original!!.secondaryMuscles else secondary,
                instructions = if (builtIn) original!!.instructions else instructions.trim(),
                tips = if (builtIn) original!!.tips else tips.trim(),
                animationKey = if (builtIn) original!!.animationKey else animKey,
                mediaUri = media,
            )
            if (original?.mediaUri != media) c.exercises.discardMedia(original?.mediaUri)
            c.exercises.save(entity)
            onSaved(id)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (exerciseId == null) "New exercise" else if (builtIn) "Edit demo media" else "Edit exercise") },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = { TextButton(onClick = ::save, enabled = name.isNotBlank()) { Text("Save") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (builtIn) {
                Text(
                    "Built-in exercises keep their name and muscles so your history stays consistent. You can attach your own GIF or video here.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                EnumDropdown("Equipment", equipment, Equipment.entries, { it.label }) { equipment = it }
                EnumDropdown("What you record", track, TrackType.entries, { it.label }) { track = it }

                SectionTitle("Primary muscles")
                MusclePicker(primary, disabled = secondary) { m ->
                    primary = if (m in primary) primary - m else primary + m
                    secondary = secondary - m
                }
                SectionTitle("Secondary muscles")
                MusclePicker(secondary, disabled = primary) { m ->
                    secondary = if (m in secondary) secondary - m else secondary + m
                    primary = primary - m
                }
                MuscleMap(Modifier.fillMaxWidth(0.6f).align(androidx.compose.ui.Alignment.CenterHorizontally), primary.toSet(), secondary.toSet(), showLabels = false)

                SectionTitle("Cartoon demo")
                AnimationPicker(animKey) { animKey = it }

                OutlinedTextField(
                    instructions, { instructions = it }, label = { Text("Instructions (one step per line)") },
                    modifier = Modifier.fillMaxWidth(), minLines = 3,
                )
                OutlinedTextField(tips, { tips = it }, label = { Text("Tips (optional)") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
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
            Button(onClick = ::save, enabled = name.isNotBlank(), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Save exercise") }
        }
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
private fun MusclePicker(selected: List<Muscle>, disabled: List<Muscle>, onToggle: (Muscle) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        MuscleGroup.entries.forEach { group ->
            Text(group.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Muscle.entries.filter { it.group == group }.forEach { m ->
                    FilterChip(selected = m in selected, onClick = { onToggle(m) }, label = { Text(m.label) }, enabled = true)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AnimationPicker(animKey: String?, onChange: (String?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val anim = FigureAnimations.get(animKey)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.width(120.dp)) {
            if (anim != null) ExerciseFigure(anim, Modifier.fillMaxWidth())
            else Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = androidx.compose.ui.Alignment.Center) { Text("None", color = MaterialTheme.colorScheme.outline) }
        }
        ExposedDropdownMenuBox(expanded, { expanded = it }, Modifier.weight(1f)) {
            OutlinedTextField(
                value = animKey?.let(::animTitle) ?: "No demo", onValueChange = {}, readOnly = true, label = { Text("Movement pattern") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) }, modifier = Modifier.menuAnchor().fillMaxWidth(),
            )
            ExposedDropdownMenu(expanded, { expanded = false }) {
                DropdownMenuItem(text = { Text("No demo") }, onClick = { onChange(null); expanded = false })
                FigureAnimations.all.keys.sorted().forEach { k ->
                    DropdownMenuItem(text = { Text(animTitle(k)) }, onClick = { onChange(k); expanded = false })
                }
            }
        }
    }
}
