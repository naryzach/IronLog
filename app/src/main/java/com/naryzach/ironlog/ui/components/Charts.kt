package com.naryzach.ironlog.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.naryzach.ironlog.data.formatWeight
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

data class ChartPoint(val label: String, val value: Double, val detail: String? = null, val date: LocalDate? = null)

/** "Nice" axis maximum (1, 2, 2.5, 5 x 10^n) so gridline labels are round numbers. */
internal fun niceCeil(value: Double): Double {
    if (value <= 0) return 1.0
    val exp = floor(log10(value))
    val base = 10.0.pow(exp)
    val f = value / base
    val nice = when { f <= 1 -> 1.0; f <= 2 -> 2.0; f <= 2.5 -> 2.5; f <= 5 -> 5.0; else -> 10.0 }
    return nice * base
}

private fun compact(v: Double): String = when {
    v >= 100_000 -> formatWeight(v / 1000) + "k"
    v >= 10_000 -> formatWeight(kotlin.math.round(v / 100) / 10) + "k"
    else -> formatWeight(v)
}

/** Simple vertical bar chart; the last bar is emphasised (the current period). */
@Composable
fun BarChart(
    points: List<ChartPoint>,
    modifier: Modifier = Modifier,
    height: Dp = 140.dp,
    barColor: Color = MaterialTheme.colorScheme.primary,
    valueSuffix: String = "",
    labelEvery: Int = 1,
) {
    val measurer = rememberTextMeasurer()
    val grid = MaterialTheme.colorScheme.outlineVariant
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    val maxVal = niceCeil(points.maxOfOrNull { it.value } ?: 1.0)
    Canvas(modifier.fillMaxWidth().height(height)) {
        val labelH = 16.dp.toPx()
        val topPad = 14.dp.toPx()
        val chartH = size.height - labelH - topPad
        val style = TextStyle(fontSize = 10.sp, color = textColor)
        drawLine(grid, Offset(0f, topPad + chartH), Offset(size.width, topPad + chartH), 1.dp.toPx())
        drawLine(grid.copy(alpha = 0.5f), Offset(0f, topPad), Offset(size.width, topPad), 1.dp.toPx())
        val slot = size.width / max(points.size, 1)
        val barW = slot * 0.62f
        points.forEachIndexed { i, p ->
            val h = (p.value / maxVal * chartH).toFloat()
            val x = i * slot + (slot - barW) / 2
            val last = i == points.lastIndex
            drawRoundRect(
                if (last) barColor else barColor.copy(alpha = 0.45f),
                Offset(x, topPad + chartH - h), Size(barW, max(h, if (p.value > 0) 2f else 0f)), CornerRadius(3.dp.toPx()),
            )
            if (p.value > 0 && (last || points.size <= 8)) {
                val l = measurer.measure(compact(p.value) + valueSuffix, style)
                drawText(l, topLeft = Offset(x + barW / 2 - l.size.width / 2f, topPad + chartH - h - l.size.height - 1.dp.toPx()))
            }
            if (i % labelEvery == 0 || last) {
                val l = measurer.measure(p.label, style)
                drawText(l, topLeft = Offset(i * slot + slot / 2 - l.size.width / 2f, topPad + chartH + 3.dp.toPx()))
            }
        }
        val maxLabel = measurer.measure(compact(maxVal) + valueSuffix, style)
        drawText(maxLabel, topLeft = Offset(0f, 0f))
    }
}

/** Line chart with tap and smooth drag-to-scrub inspection. Values are plotted left (oldest) to right (newest). */
@Composable
fun LineChart(
    points: List<ChartPoint>,
    modifier: Modifier = Modifier,
    height: Dp = 200.dp,
    unit: String = "",
    lineColor: Color = MaterialTheme.colorScheme.primary,
) {
    if (points.isEmpty()) {
        Box(modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
            Text("No data yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    val measurer = rememberTextMeasurer()
    val grid = MaterialTheme.colorScheme.outlineVariant
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    val tooltipBg = MaterialTheme.colorScheme.inverseSurface
    val tooltipFg = MaterialTheme.colorScheme.inverseOnSurface
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerLow
    var selected by remember(points) { mutableIntStateOf(points.lastIndex) }
    val safeSelected = selected.coerceIn(0, points.lastIndex)

    val minV = points.minOf { it.value }
    val maxV = points.maxOf { it.value }
    val span = max(maxV - minV, maxV * 0.1).coerceAtLeast(1.0)
    val lo = max(0.0, floor((minV - span * 0.15) / niceStep(span)) * niceStep(span))
    val hi = ceil((maxV + span * 0.15) / niceStep(span)) * niceStep(span)

    val xFractions = remember(points) {
        if (points.size <= 1) {
            listOf(0.5f)
        } else if (points.any { it.date == null }) {
            points.indices.map { it.toFloat() / points.lastIndex }
        } else {
            val dates = points.map { it.date!! }
            val countsOnDate = dates.groupingBy { it }.eachCount()
            val seenOnDate = HashMap<LocalDate, Int>()
            val adjustedDays = dates.map { d ->
                val total = countsOnDate[d] ?: 1
                val seen = seenOnDate.getOrDefault(d, 0)
                seenOnDate[d] = seen + 1
                if (total > 1) {
                    d.toEpochDay().toDouble() + (seen.toDouble() / total) * 0.5
                } else {
                    d.toEpochDay().toDouble()
                }
            }
            val minDay = adjustedDays.minOrNull() ?: 0.0
            val maxDay = adjustedDays.maxOrNull() ?: 0.0
            val span = maxDay - minDay
            if (span <= 0.0) {
                points.indices.map { it.toFloat() / points.lastIndex }
            } else {
                adjustedDays.map { ((it - minDay) / span).toFloat().coerceIn(0f, 1f) }
            }
        }
    }

    val animatedFraction by animateFloatAsState(
        targetValue = xFractions.getOrElse(safeSelected) { 0.5f },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "chartFraction",
    )
    val animatedValue by animateFloatAsState(
        targetValue = points[safeSelected].value.toFloat(),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "chartValue",
    )

    fun pickIndex(xPx: Float, widthPx: Int, leftPx: Float, rightPx: Float): Int {
        val w = (widthPx - leftPx - rightPx).coerceAtLeast(1f)
        var closestIdx = 0
        var closestDist = Float.MAX_VALUE
        for (i in points.indices) {
            val px = leftPx + w * xFractions.getOrElse(i) { 0.5f }
            val dist = abs(px - xPx)
            if (dist < closestDist) {
                closestDist = dist
                closestIdx = i
            }
        }
        return closestIdx
    }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .pointerInput(points) {
                detectTapGestures { offset ->
                    selected = pickIndex(offset.x, size.width, 40.dp.toPx(), 8.dp.toPx())
                }
            }
            .pointerInput(points) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        selected = pickIndex(offset.x, size.width, 40.dp.toPx(), 8.dp.toPx())
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        selected = pickIndex(change.position.x, size.width, 40.dp.toPx(), 8.dp.toPx())
                    },
                )
            },
    ) {
        val left = 40.dp.toPx()
        val right = 8.dp.toPx()
        val hasDetail = points.any { !it.detail.isNullOrBlank() }
        val top = if (hasDetail) 38.dp.toPx() else 24.dp.toPx()
        val bottom = 20.dp.toPx()
        val w = size.width - left - right
        val h = size.height - top - bottom
        val style = TextStyle(fontSize = 10.sp, color = textColor)
        fun x(i: Int) = left + w * xFractions.getOrElse(i) { 0.5f }
        fun y(v: Double) = (top + h * (1 - (v - lo) / (hi - lo))).toFloat()

        // gridlines on round numbers (multiples of a 1 / 2 / 2.5 / 5 x 10^n step), not thirds of an odd range
        val tickStep = niceStep(span)
        val tickCount = ((hi - lo) / tickStep + 0.5).toInt().coerceIn(1, 8)
        for (g in 0..tickCount) {
            val v = lo + tickStep * g
            if (v > hi + 1e-9) break
            drawLine(grid.copy(alpha = if (g == 0) 1f else 0.5f), Offset(left, y(v)), Offset(size.width - right, y(v)), 1.dp.toPx())
            val l = measurer.measure(compact(v), style)
            drawText(l, topLeft = Offset(left - l.size.width - 4.dp.toPx(), y(v) - l.size.height / 2f))
        }
        val first = measurer.measure(points.first().label, style)
        drawText(first, topLeft = Offset(left, size.height - first.size.height))
        if (points.size > 1) {
            val last = measurer.measure(points.last().label, style)
            drawText(last, topLeft = Offset(size.width - right - last.size.width, size.height - last.size.height))
        }

        val path = Path()
        points.forEachIndexed { i, p -> if (i == 0) path.moveTo(x(i), y(p.value)) else path.lineTo(x(i), y(p.value)) }
        drawPath(path, lineColor, style = Stroke(if (points.size > 80) 2.dp.toPx() else 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (points.size <= 50) {
            val dotRadius = if (points.size > 25) 2.2.dp.toPx() else 3.dp.toPx()
            points.forEachIndexed { i, p ->
                if (i != safeSelected) drawCircle(lineColor, dotRadius, Offset(x(i), y(p.value)))
            }
        }
        val sel = points[safeSelected]
        val sx = left + w * animatedFraction
        val sy = y(animatedValue.toDouble())
        drawLine(lineColor.copy(alpha = 0.35f), Offset(sx, top), Offset(sx, top + h), 1.dp.toPx())
        drawCircle(lineColor.copy(alpha = 0.24f), 8.dp.toPx(), Offset(sx, sy))
        drawCircle(surfaceColor, 5.dp.toPx(), Offset(sx, sy))
        drawCircle(lineColor, 4.dp.toPx(), Offset(sx, sy))

        val headline = measurer.measure(
            "${sel.label} · ${formatWeight(sel.value)}$unit",
            TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = tooltipFg),
        )
        val detailLayout = sel.detail?.takeIf { it.isNotBlank() }?.let {
            measurer.measure(it, TextStyle(fontSize = 10.sp, color = tooltipFg.copy(alpha = 0.85f)))
        }
        val padH = 8.dp.toPx()
        val padV = 4.dp.toPx()
        val boxW = max(headline.size.width, detailLayout?.size?.width ?: 0) + padH * 2
        val boxH = headline.size.height + (detailLayout?.let { it.size.height + 1.dp.toPx() } ?: 0f) + padV * 2
        val tx = (sx - boxW / 2f).coerceIn(0f, size.width - boxW)
        drawRoundRect(tooltipBg, Offset(tx, 0f), Size(boxW, boxH), CornerRadius(8.dp.toPx()))
        drawText(headline, topLeft = Offset(tx + (boxW - headline.size.width) / 2f, padV))
        if (detailLayout != null) {
            drawText(
                detailLayout,
                topLeft = Offset(tx + (boxW - detailLayout.size.width) / 2f, padV + headline.size.height + 1.dp.toPx()),
            )
        }
    }
}

private fun niceStep(span: Double): Double = niceCeil(span / 3)
