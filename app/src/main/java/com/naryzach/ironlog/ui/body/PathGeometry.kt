package com.naryzach.ironlog.ui.body

import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Tiny SVG-path generators. They are pure Kotlin (no Android types) so the exact same path strings can be
 * previewed in a browser during development and parsed by Compose's PathParser at runtime.
 */
internal object PathGeometry {
    /** A center-line point with the half-width of the limb at that point. */
    data class TP(val x: Float, val y: Float, val w: Float)

    private fun f(v: Float) = String.format(Locale.US, "%.1f", v)
    private fun pt(x: Float, y: Float) = "${f(x)} ${f(y)}"

    /** A smooth tapered tube (limb / muscle belly) following the given center line, with rounded ends. */
    fun tube(vararg points: TP): String {
        require(points.size >= 2)
        val first = points.first(); val second = points[1]
        val last = points.last(); val prev = points[points.size - 2]
        fun unit(dx: Float, dy: Float): Pair<Float, Float> {
            val len = sqrt(dx * dx + dy * dy).coerceAtLeast(0.0001f); return dx / len to dy / len
        }
        val (sx, sy) = unit(first.x - second.x, first.y - second.y)
        val (ex, ey) = unit(last.x - prev.x, last.y - prev.y)
        val all = ArrayList<TP>()
        all.add(TP(first.x + sx * first.w * 0.85f, first.y + sy * first.w * 0.85f, first.w * 0.5f))
        all.addAll(points)
        all.add(TP(last.x + ex * last.w * 0.85f, last.y + ey * last.w * 0.85f, last.w * 0.5f))

        val left = ArrayList<Pair<Float, Float>>()
        val right = ArrayList<Pair<Float, Float>>()
        for (i in all.indices) {
            val a = all[(i - 1).coerceAtLeast(0)]
            val b = all[(i + 1).coerceAtMost(all.lastIndex)]
            val (tx, ty) = unit(b.x - a.x, b.y - a.y)
            val nx = -ty; val ny = tx
            val p = all[i]
            left.add(p.x + nx * p.w to p.y + ny * p.w)
            right.add(p.x - nx * p.w to p.y - ny * p.w)
        }
        val sb = StringBuilder("M ${pt(left[0].first, left[0].second)}")
        sb.append(catmull(left))
        sb.append(" L ${pt(right.last().first, right.last().second)}")
        sb.append(catmull(right.reversed()))
        sb.append(" Z")
        return sb.toString()
    }

    private fun catmull(q: List<Pair<Float, Float>>): String {
        val sb = StringBuilder()
        for (i in 0 until q.lastIndex) {
            val p0 = q[(i - 1).coerceAtLeast(0)]; val p1 = q[i]; val p2 = q[i + 1]; val p3 = q[(i + 2).coerceAtMost(q.lastIndex)]
            val c1x = p1.first + (p2.first - p0.first) / 6f; val c1y = p1.second + (p2.second - p0.second) / 6f
            val c2x = p2.first - (p3.first - p1.first) / 6f; val c2y = p2.second - (p3.second - p1.second) / 6f
            sb.append(" C ${pt(c1x, c1y)} ${pt(c2x, c2y)} ${pt(p2.first, p2.second)}")
        }
        return sb.toString()
    }

    /** Ellipse, optionally rotated [deg] degrees clockwise about its center. */
    fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float, deg: Float = 0f): String {
        val k = 0.5522847f
        val a = deg * PI.toFloat() / 180f
        val ca = cos(a); val sa = sin(a)
        fun r(x: Float, y: Float) = (cx + x * ca - y * sa) to (cy + x * sa + y * ca)
        val p = listOf(
            r(rx, 0f), r(rx, ry * k), r(rx * k, ry), r(0f, ry), r(-rx * k, ry), r(-rx, ry * k), r(-rx, 0f),
            r(-rx, -ry * k), r(-rx * k, -ry), r(0f, -ry), r(rx * k, -ry), r(rx, -ry * k),
        )
        return "M ${pt(p[0].first, p[0].second)} " +
            "C ${pt(p[1].first, p[1].second)} ${pt(p[2].first, p[2].second)} ${pt(p[3].first, p[3].second)} " +
            "C ${pt(p[4].first, p[4].second)} ${pt(p[5].first, p[5].second)} ${pt(p[6].first, p[6].second)} " +
            "C ${pt(p[7].first, p[7].second)} ${pt(p[8].first, p[8].second)} ${pt(p[9].first, p[9].second)} " +
            "C ${pt(p[10].first, p[10].second)} ${pt(p[11].first, p[11].second)} ${pt(p[0].first, p[0].second)} Z"
    }

    fun roundRect(x: Float, y: Float, w: Float, h: Float, r: Float): String =
        "M ${pt(x + r, y)} L ${pt(x + w - r, y)} Q ${pt(x + w, y)} ${pt(x + w, y + r)} L ${pt(x + w, y + h - r)} " +
            "Q ${pt(x + w, y + h)} ${pt(x + w - r, y + h)} L ${pt(x + r, y + h)} Q ${pt(x, y + h)} ${pt(x, y + h - r)} " +
            "L ${pt(x, y + r)} Q ${pt(x, y)} ${pt(x + r, y)} Z"
}
