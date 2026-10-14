package com.naryzach.ironlog.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.formatWeight
import com.naryzach.ironlog.data.settings.PlateColors
import com.naryzach.ironlog.domain.PlateLoad
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** The user's own plate colours for the current unit (see Bars & plates); empty means "all standard". */
val LocalPlateColors = compositionLocalOf<PlateColors> { emptyMap() }

/** Colour lookup for plates, honouring the user's overrides. Call from composition, use the result anywhere (e.g. inside a Canvas). */
@Composable
fun rememberPlateColors(unit: WeightUnit): (Double) -> Color {
    val overrides = LocalPlateColors.current
    return remember(overrides, unit) { { w: Double -> PlateStyle.color(w, unit, overrides) } }
}

/** Standard plate colours (IWF-style for kg; common gym colours for lb). */
object PlateStyle {
    /** Colour to draw a plate with: the user's override for that weight if there is one, otherwise the standard colour. */
    fun color(weight: Double, unit: WeightUnit, overrides: PlateColors): Color =
        overrides.entries.firstOrNull { abs(it.key - weight) < 0.005 }?.let { Color(it.value) } ?: standardColor(weight, unit)

    fun standardColor(weight: Double, unit: WeightUnit): Color = if (unit == WeightUnit.KG) when {
        weight >= 25 -> Color(0xFFD32F2F)
        weight >= 20 -> Color(0xFF1E5FBF)
        weight >= 15 -> Color(0xFFF2C300)
        weight >= 10 -> Color(0xFF2E9E5B)
        weight >= 5 -> Color(0xFFF2F2F2)
        weight >= 2.5 -> Color(0xFFB71C1C)
        weight >= 2 -> Color(0xFF1E5FBF)
        weight >= 1.5 -> Color(0xFFF2C300)
        weight >= 1 -> Color(0xFF2E9E5B)
        else -> Color(0xFFBDBDBD)
    } else when {
        weight >= 45 -> Color(0xFF1E5FBF)
        weight >= 35 -> Color(0xFFF2C300)
        weight >= 25 -> Color(0xFF2E9E5B)
        weight >= 10 -> Color(0xFFF2F2F2)
        weight >= 5 -> Color(0xFFD32F2F)
        else -> Color(0xFFBDBDBD)
    }

    fun onColor(c: Color): Color = if (c.red * 0.299f + c.green * 0.587f + c.blue * 0.114f > 0.62f) Color(0xFF1B1B1B) else Color.White

    /** Plate diameter as a fraction of the largest standard plate (450 mm), roughly matching real plates. */
    fun diameterFraction(weight: Double, unit: WeightUnit): Float {
        val reference = if (unit == WeightUnit.KG) 20.0 else 45.0
        return max(0.34, min(1.0, sqrt(weight / reference))).toFloat()
    }

    fun thicknessFraction(weight: Double, unit: WeightUnit): Float {
        val reference = if (unit == WeightUnit.KG) 25.0 else 45.0
        return (0.45 + 0.55 * min(1.0, sqrt(weight / reference))).toFloat()
    }
}

/**
 * Side-on picture of a barbell (or a plate-loaded dumbbell handle) with the plates for [load] on both ends.
 * Plates go on heaviest-first, closest to the centre.
 */
@Composable
fun BarbellDiagram(
    load: PlateLoad,
    unit: WeightUnit,
    modifier: Modifier = Modifier,
    handle: Boolean = false,
    height: Dp = 150.dp,
) {
    val measurer = rememberTextMeasurer()
    val scheme = MaterialTheme.colorScheme
    val steel = Color(0xFF9AA5B1)
    val steelDark = Color(0xFF6B7683)
    val plateColor = rememberPlateColors(unit)
    Canvas(modifier.fillMaxWidth().height(height)) {
        val cy = size.height / 2
        val maxPlateH = size.height * 0.92f
        val plates = load.perSide
        val shaftHalf = if (handle) size.width * 0.07f else size.width * 0.10f
        val capW = size.width * 0.03f
        val gap = 1.5.dp.toPx()
        val shoulderGap = 3.dp.toPx()

        // plate thickness, shrunk if they would not fit on the sleeve
        val rawThickness = plates.map { (7.dp.toPx() + 10.dp.toPx() * PlateStyle.thicknessFraction(it, unit)) }
        val sleeveRoom = size.width / 2 - shaftHalf - capW - shoulderGap
        val needed = rawThickness.sum() + gap * plates.size
        val k = if (needed > sleeveRoom && needed > 0) sleeveRoom / needed else 1f

        val barH = size.height * 0.07f
        val sleeveH = size.height * 0.13f
        // bar: shaft + sleeves + end caps
        drawRoundRect(steel, Offset(capW, cy - barH / 2), Size(size.width - capW * 2, barH), CornerRadius(barH / 2))
        drawRoundRect(steelDark, Offset(0f, cy - sleeveH / 2), Size(size.width, sleeveH), CornerRadius(sleeveH / 2))
        drawRect(steel, Offset(size.width / 2 - shaftHalf, cy - barH / 2), Size(shaftHalf * 2, barH))
        // collars where the sleeve begins
        for (side in listOf(-1, 1)) {
            val x = size.width / 2 + side * shaftHalf
            drawRect(steelDark, Offset(x - 1.5.dp.toPx(), cy - sleeveH * 0.95f), Size(3.dp.toPx(), sleeveH * 1.9f))
        }

        for (side in listOf(-1, 1)) {
            var x = size.width / 2 + side * (shaftHalf + shoulderGap)
            plates.forEachIndexed { i, w ->
                val t = rawThickness[i] * k
                val h = maxPlateH * PlateStyle.diameterFraction(w, unit)
                val left = if (side < 0) x - t else x
                val color = plateColor(w)
                drawRoundRect(color, Offset(left, cy - h / 2), Size(t, h), CornerRadius(3.dp.toPx()))
                drawRoundRect(Color.Black.copy(alpha = 0.35f), Offset(left, cy - h / 2), Size(t, h), CornerRadius(3.dp.toPx()), style = Stroke(1.dp.toPx()))
                if (t >= 12.dp.toPx() && h > 30.dp.toPx()) {
                    val text = formatWeight(w)
                    val layout = measurer.measure(text, TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PlateStyle.onColor(color)))
                    rotate(-90f, pivot = Offset(left + t / 2, cy)) {
                        drawText(layout, topLeft = Offset(left + t / 2 - layout.size.width / 2f, cy - layout.size.height / 2f))
                    }
                }
                x += side * (t + gap)
            }
        }
        if (plates.isEmpty()) {
            val layout = measurer.measure(
                if (handle) "No plates" else "Empty bar",
                TextStyle(fontSize = 12.sp, color = scheme.onSurfaceVariant),
            )
            drawText(layout, topLeft = Offset(size.width / 2 - layout.size.width / 2f, cy - sleeveH - layout.size.height - 6.dp.toPx()))
        }
    }
}

/** A fixed (hex-head) dumbbell with its weight printed on the heads. */
@Composable
fun FixedDumbbellDiagram(weightText: String, modifier: Modifier = Modifier, height: Dp = 120.dp) {
    val measurer = rememberTextMeasurer()
    val steel = Color(0xFF6B7683)
    val head = Color(0xFF2B2F3A)
    Canvas(modifier.fillMaxWidth().height(height)) {
        val cy = size.height / 2
        val headW = size.width * 0.20f
        val headH = size.height * 0.80f
        val handleH = size.height * 0.12f
        drawRoundRect(steel, Offset(size.width * 0.18f, cy - handleH / 2), Size(size.width * 0.64f, handleH), CornerRadius(handleH / 2))
        for (side in listOf(0, 1)) {
            val left = if (side == 0) size.width * 0.08f else size.width * 0.72f
            val cut = headH * 0.22f
            val path = Path().apply {
                moveTo(left + cut * 0.4f, cy - headH / 2); lineTo(left + headW - cut * 0.4f, cy - headH / 2)
                lineTo(left + headW, cy - headH / 2 + cut); lineTo(left + headW, cy + headH / 2 - cut)
                lineTo(left + headW - cut * 0.4f, cy + headH / 2); lineTo(left + cut * 0.4f, cy + headH / 2)
                lineTo(left, cy + headH / 2 - cut); lineTo(left, cy - headH / 2 + cut); close()
            }
            drawPath(path, head)
            val layout = measurer.measure(weightText, TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White))
            drawText(layout, topLeft = Offset(left + headW / 2 - layout.size.width / 2f, cy - layout.size.height / 2f))
        }
    }
}
