package com.naryzach.ironlog.ui.body

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import com.naryzach.ironlog.data.Muscle
import com.naryzach.ironlog.ui.theme.extra

private class ParsedPiece(val path: Path, val mirror: Boolean)
private class ParsedMuscle(val muscle: Muscle, val path: Path, val mirror: Boolean)
private class ParsedView(
    val silhouette: List<ParsedPiece>,
    val muscles: List<ParsedMuscle>,
    val strokes: List<ParsedPiece>,
    val dots: List<ParsedPiece>,
)

private fun parse(d: String): Path = PathParser().parsePathString(d).toPath()

private fun BodyView.parsed() = ParsedView(
    silhouette = silhouette.map { ParsedPiece(parse(it.d), it.mirror) },
    muscles = muscles.map { ParsedMuscle(it.muscle, parse(it.d), it.mirror) },
    strokes = strokes.map { ParsedPiece(parse(it.d), it.mirror) },
    dots = dots.map { ParsedPiece(parse(it.d), it.mirror) },
)

// Paths are parsed once per process; they never change.
private val frontParsed by lazy { BodyShapes.front.parsed() }
private val backParsed by lazy { BodyShapes.back.parsed() }

/** How strongly a muscle is highlighted. */
sealed interface MuscleTint {
    data object Idle : MuscleTint
    data object Primary : MuscleTint
    data object Secondary : MuscleTint
    /** 0..1 training load for heat maps. */
    data class Heat(val level: Float) : MuscleTint
}

/** Draws a left-half shape and, when [mirror] is set, its reflection about the body center line. */
private fun DrawScope.bothSides(mirror: Boolean, block: DrawScope.() -> Unit) {
    block()
    if (mirror) withTransform({ translate(BodyShapes.WIDTH, 0f); scale(-1f, 1f, Offset.Zero) }) { block() }
}

@Composable
private fun BodyCanvas(view: ParsedView, tintOf: (Muscle) -> MuscleTint, modifier: Modifier) {
    val extra = MaterialTheme.extra
    val outline = extra.bodyOutline
    Canvas(modifier.aspectRatio(BodyShapes.WIDTH / BodyShapes.HEIGHT)) {
        val s = size.width / BodyShapes.WIDTH
        withTransform({ scale(s, s, Offset.Zero) }) {
            // Pass 1: fat outline under everything; pass 2: fill covers interior seams so only the outer edge remains.
            for (p in view.silhouette) bothSides(p.mirror) {
                drawPath(p.path, outline, style = Stroke(width = 3.2f, join = StrokeJoin.Round, cap = StrokeCap.Round))
            }
            for (p in view.silhouette) bothSides(p.mirror) { drawPath(p.path, extra.body) }
            for (m in view.muscles) bothSides(m.mirror) {
                val fill = when (val t = tintOf(m.muscle)) {
                    MuscleTint.Idle -> extra.muscleIdle
                    MuscleTint.Primary -> extra.muscleHot
                    MuscleTint.Secondary -> extra.muscleWarm
                    is MuscleTint.Heat -> muscleHeatColor(t.level, extra.muscleIdle, extra.muscleWarm, extra.muscleHot)
                }
                drawPath(m.path, fill)
                drawPath(m.path, outline.copy(alpha = 0.35f), style = Stroke(width = 0.8f, join = StrokeJoin.Round))
            }
            for (p in view.strokes) bothSides(p.mirror) {
                drawPath(p.path, outline, style = Stroke(width = 1.4f, cap = StrokeCap.Round))
            }
            for (p in view.dots) bothSides(p.mirror) { drawPath(p.path, outline) }
        }
    }
}

fun muscleHeatColor(level: Float, idle: Color, warm: Color, hot: Color): Color {
    val l = level.coerceIn(0f, 1f)
    return if (l <= 0.001f) idle else if (l < 0.5f) lerp(idle, warm, l / 0.5f) else lerp(warm, hot, (l - 0.5f) / 0.5f)
}

/**
 * Front and back cartoon body charts. Pass [primary] / [secondary] for an exercise's muscles, or [heat]
 * (muscle -> 0..1) for a training-load heat map.
 */
@Composable
fun MuscleMap(
    modifier: Modifier = Modifier,
    primary: Set<Muscle> = emptySet(),
    secondary: Set<Muscle> = emptySet(),
    heat: Map<Muscle, Float>? = null,
    showLabels: Boolean = true,
) {
    val tintOf: (Muscle) -> MuscleTint = { m ->
        when {
            heat != null -> MuscleTint.Heat(heat[m] ?: 0f)
            m in primary -> MuscleTint.Primary
            m in secondary -> MuscleTint.Secondary
            else -> MuscleTint.Idle
        }
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            BodyCanvas(frontParsed, tintOf, Modifier.fillMaxWidth())
            if (showLabels) Text("Front", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            BodyCanvas(backParsed, tintOf, Modifier.fillMaxWidth())
            if (showLabels) Text("Back", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
