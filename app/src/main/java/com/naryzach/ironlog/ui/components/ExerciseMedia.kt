package com.naryzach.ironlog.ui.components

import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.ui.figure.DemoBuilder
import com.naryzach.ironlog.ui.figure.ExerciseFigure
import com.naryzach.ironlog.ui.figure.FigureAnimations
import com.naryzach.ironlog.ui.figure.FigureView
import java.io.File

private val videoExtensions = setOf("mp4", "webm", "mkv", "mov", "3gp", "m4v")

fun isVideo(uri: String): Boolean = uri.substringBefore('?').substringAfterLast('.', "").lowercase() in videoExtensions

/** A user supplied GIF / image (via Coil) or looping, muted video. [source] is a file path or http(s) URL. */
@Composable
fun UserMedia(source: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    if (isVideo(source)) {
        AndroidView(
            modifier = modifier,
            factory = { ctx ->
                VideoView(ctx).apply {
                    setVideoURI(if (source.startsWith("http")) Uri.parse(source) else Uri.fromFile(File(source)))
                    setOnPreparedListener { mp -> mp.isLooping = true; mp.setVolume(0f, 0f); start() }
                }
            },
            onRelease = { it.stopPlayback() },
        )
    } else {
        AsyncImage(
            model = ImageRequest.Builder(context).data(if (source.startsWith("http")) source else File(source)).crossfade(true).build(),
            contentDescription = "Exercise demonstration",
            modifier = modifier,
            contentScale = ContentScale.Fit,
        )
    }
}

/**
 * The demonstration panel for an exercise: your own GIF/video if you attached one, the built-in cartoon
 * animation otherwise; when both exist you can flip between them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseDemo(exercise: ExerciseEntity, modifier: Modifier = Modifier) {
    val anims = remember(exercise.animationKey, exercise.demoSpec) { DemoBuilder.resolveAnims(exercise) }
    val views = remember(anims) { anims.map { it.view }.distinct().sortedBy { it.ordinal } }
    var view by rememberSaveable(exercise.id, views) { mutableStateOf(views.firstOrNull() ?: FigureView.SIDE) }
    val anim = anims.firstOrNull { it.view == view } ?: anims.firstOrNull()
    val isStretch = remember(exercise.id, exercise.name, exercise.animationKey, exercise.demoSpec) {
        exercise.id == "stretching" ||
            "stretch" in exercise.name.lowercase() ||
            FigureAnimations.isStretchAnimation(exercise.animationKey)
    }
    val media = exercise.mediaUri?.takeIf { it.isNotBlank() }
    var showMedia by rememberSaveable(exercise.id, media) { mutableStateOf(media != null) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth().aspectRatio(1.35f),
        ) {
            Box(Modifier.padding(8.dp), contentAlignment = Alignment.Center) {
                when {
                    media != null && (showMedia || anim == null) -> UserMedia(media, Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)))
                    anim != null -> ExerciseFigure(
                        anim = anim,
                        modifier = Modifier.fillMaxHeight(),
                        primaryMuscles = exercise.primaryMuscles,
                        secondaryMuscles = exercise.secondaryMuscles,
                        isStretch = isStretch,
                    )
                    else -> Text(
                        "No demo yet - attach a GIF or video from the edit screen.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            }
        }
        val showingCartoon = anim != null && !(media != null && showMedia)
        if (media != null && anim != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = showMedia, onClick = { showMedia = true }, label = { Text("My media") })
                FilterChip(selected = !showMedia, onClick = { showMedia = false }, label = { Text("Cartoon") })
            }
        }
        if (showingCartoon && views.size > 1) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                views.forEachIndexed { i, v ->
                    SegmentedButton(
                        selected = view == v, onClick = { view = v },
                        shape = SegmentedButtonDefaults.itemShape(i, views.size),
                    ) { Text(if (v == FigureView.SIDE) "Side view" else "Front view") }
                }
            }
        }
    }
}
