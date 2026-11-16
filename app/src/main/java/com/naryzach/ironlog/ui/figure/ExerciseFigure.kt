package com.naryzach.ironlog.ui.figure

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import com.naryzach.ironlog.data.Muscle
import com.naryzach.ironlog.ui.theme.extra

/** The looping cartoon demo of an exercise movement. */
@Composable
fun ExerciseFigure(
    anim: FigureAnim,
    modifier: Modifier = Modifier,
    loopMillis: Int = (anim.loopSeconds * 1000).toInt(),
    primaryMuscles: Collection<Muscle>? = null,
    secondaryMuscles: Collection<Muscle>? = null,
    isStretch: Boolean = FigureAnimations.isStretchAnimation(anim.key),
) {
    val transition = rememberInfiniteTransition(label = "figure")
    val t = transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(loopMillis, easing = LinearEasing), RepeatMode.Restart),
        label = "figureT",
    )
    val colors = rememberFigureColors()
    val (primaryParts, secondaryParts) = remember(anim.key, anim.accent, primaryMuscles, secondaryMuscles, isStretch) {
        FigureRenderer.partsForMuscles(primaryMuscles, secondaryMuscles, anim.accent, isStretch)
    }
    Canvas(modifier.aspectRatio(1f)) {
        val s = size.width / 100f
        // t is read here, inside the draw phase, so each animation tick only redraws instead of recomposing.
        for (prim in FigureRenderer.frame(anim, t.value, primaryParts, secondaryParts)) drawPrim(prim, s, colors)
    }
}

/** The theme's colours for each part of a figure. */
@Composable
internal fun rememberFigureColors(): Map<Role, Color> {
    val scheme = MaterialTheme.colorScheme
    val extra = MaterialTheme.extra
    return mapOf(
        Role.BODY to scheme.onSurface,
        Role.BODY_FAR to lerp(scheme.onSurface, scheme.surfaceContainerLowest, 0.62f),
        Role.ACCENT to extra.muscleHot,
        Role.ACCENT_FAR to lerp(extra.muscleHot, scheme.surfaceContainerLowest, 0.55f),
        Role.SECONDARY to extra.muscleWarm,
        Role.SECONDARY_FAR to lerp(extra.muscleWarm, scheme.surfaceContainerLowest, 0.55f),
        Role.PROP to scheme.secondary,
        Role.PROP_SOFT to scheme.outlineVariant,
        Role.GROUND to scheme.outlineVariant,
    )
}

internal fun DrawScope.drawPrim(prim: Prim, s: Float, colors: Map<Role, Color>) {
    when (prim) {
        is Prim.Seg -> drawLine(
            colors.getValue(prim.role), Offset(prim.a.x * s, prim.a.y * s), Offset(prim.b.x * s, prim.b.y * s),
            strokeWidth = prim.width * s, cap = StrokeCap.Round,
        )
        is Prim.Dot -> {
            val c = Offset(prim.c.x * s, prim.c.y * s)
            if (prim.filled) drawCircle(colors.getValue(prim.role), prim.r * s, c)
            else drawCircle(colors.getValue(prim.role), prim.r * s, c, style = Stroke(prim.stroke * s))
        }
        is Prim.Poly -> {
            val path = Path()
            prim.points.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x * s, p.y * s) else path.lineTo(p.x * s, p.y * s) }
            path.close()
            if (prim.filled) drawPath(path, colors.getValue(prim.role))
            else drawPath(path, colors.getValue(prim.role), style = Stroke(prim.stroke * s))
        }
    }
}

/**
 * One frozen frame of a movement: the most recognisable position (the end of the rep), for places that need to say
 * "this is the version" at a glance without the cost of an animation per row. The picture is zoomed to fit the
 * figure and its equipment, so a lying exercise is as legible as a standing one.
 */
@Composable
fun ExerciseStill(
    anim: FigureAnim,
    modifier: Modifier = Modifier,
    primaryMuscles: Collection<Muscle>? = null,
    secondaryMuscles: Collection<Muscle>? = null,
    isStretch: Boolean = FigureAnimations.isStretchAnimation(anim.key),
) {
    val colors = rememberFigureColors()
    val framed = remember(anim, primaryMuscles, secondaryMuscles, isStretch) {
        val (primaryParts, secondaryParts) = FigureRenderer.partsForMuscles(primaryMuscles, secondaryMuscles, anim.accent, isStretch)
        val prims = FigureRenderer.frame(anim, FigureRenderer.keyTimes(anim).last(), primaryParts, secondaryParts)
            .filter { it.roleOf() != Role.GROUND }
        prims to bounds(prims)
    }
    Canvas(modifier.aspectRatio(1f)) {
        val (prims, box) = framed
        val w = (box.right - box.left).coerceAtLeast(1f)
        val h = (box.bottom - box.top).coerceAtLeast(1f)
        val s = size.width / maxOf(w, h)
        val dx = (size.width - w * s) / 2f - box.left * s
        val dy = (size.height - h * s) / 2f - box.top * s
        translate(dx, dy) { for (prim in prims) drawPrim(prim, s, colors) }
    }
}

private fun Prim.roleOf(): Role = when (this) {
    is Prim.Seg -> role
    is Prim.Dot -> role
    is Prim.Poly -> role
}

/** The box (with a little margin) that holds everything drawn, in the figure's 0..100 space. */
private fun bounds(prims: List<Prim>): Rect {
    var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
    fun add(x: Float, y: Float, pad: Float) { l = minOf(l, x - pad); t = minOf(t, y - pad); r = maxOf(r, x + pad); b = maxOf(b, y + pad) }
    for (p in prims) when (p) {
        is Prim.Seg -> { add(p.a.x, p.a.y, p.width / 2); add(p.b.x, p.b.y, p.width / 2) }
        is Prim.Dot -> add(p.c.x, p.c.y, p.r + if (p.filled) 0f else p.stroke / 2)
        is Prim.Poly -> p.points.forEach { add(it.x, it.y, if (p.filled) 0f else p.stroke / 2) }
    }
    if (l > r) return Rect(0f, 0f, 100f, 100f)
    val margin = 3f
    // a very flat or very narrow figure is not blown up past what reads well
    val minSide = 38f
    val cx = (l + r) / 2; val cy = (t + b) / 2
    val half = maxOf((r - l) / 2 + margin, (b - t) / 2 + margin, minSide / 2)
    return Rect(cx - half, cy - half, cx + half, cy + half)
}
