package com.naryzach.ironlog.ui.body

import com.naryzach.ironlog.data.Muscle
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Development aid: renders the body shapes to an HTML page (app/build/previews/muscle_map.html) so the
 * cartoon anatomy can be eyeballed in a browser. It also asserts every muscle has a region on some view.
 */
class BodyPreviewTest {
    private fun group(pieces: List<BodyPiece>, attrs: (BodyPiece) -> String): String = pieces.joinToString("\n") { p ->
        val one = """<path d="${p.d}" ${attrs(p)}/>"""
        if (p.mirror) one + """<path d="${p.d}" transform="translate(200,0) scale(-1,1)" ${attrs(p)}/>""" else one
    }

    private fun svg(view: BodyView, highlight: Map<Muscle, String>, labels: Boolean): String {
        val sil = group(view.silhouette) { """fill="#e9dfd6" stroke="#3b2f2f" stroke-width="3" stroke-linejoin="round"""" }
        val silFill = group(view.silhouette) { """fill="#e9dfd6" stroke="none"""" }
        val muscles = view.muscles.joinToString("\n") { m ->
            val fill = highlight[m.muscle] ?: "#d6c9be"
            val one = """<path d="${m.d}" fill="$fill" stroke="#8a7a6e" stroke-width="0.8" stroke-linejoin="round"><title>${m.muscle.label}</title></path>"""
            if (m.mirror) one + one.replace("<path ", """<path transform="translate(200,0) scale(-1,1)" """) else one
        }
        val strokes = group(view.strokes) { """fill="none" stroke="#3b2f2f" stroke-width="1.4" stroke-linecap="round"""" }
        val dots = group(view.dots) { """fill="#3b2f2f"""" }
        return """<svg viewBox="0 0 200 400" width="260" height="520" xmlns="http://www.w3.org/2000/svg">$sil$silFill$muscles$strokes$dots</svg>"""
    }

    @Test
    fun writePreview() {
        val palette = Muscle.entries.withIndex().associate { (i, m) -> m to "hsl(${(i * 47) % 360},70%,58%)" }
        val allOn = { v: BodyView -> svg(v, palette, true) }
        val legend = Muscle.entries.joinToString("") {
            """<span style="display:inline-block;margin:2px 6px"><i style="display:inline-block;width:12px;height:12px;background:${palette[it]}"></i> ${it.label}</span>"""
        }
        val chestOnly = svg(BodyShapes.front, mapOf(Muscle.CHEST to "#e5484d", Muscle.FRONT_DELTS to "#f5a524", Muscle.BICEPS to "#f5a524"), false)
        val backOnly = svg(BodyShapes.back, mapOf(Muscle.LATS to "#e5484d", Muscle.UPPER_BACK to "#e5484d", Muscle.REAR_DELTS to "#f5a524", Muscle.TRICEPS to "#f5a524"), false)
        val html = """<!doctype html><html><body style="font-family:sans-serif;background:#faf6f1">
            <h3>All muscles (distinct colours)</h3><div style="display:flex;gap:16px">${allOn(BodyShapes.front)}${allOn(BodyShapes.back)}</div>
            <div>$legend</div>
            <h3>Highlight samples</h3><div style="display:flex;gap:16px">$chestOnly$backOnly</div>
            </body></html>"""
        val out = File("build/previews").apply { mkdirs() }.resolve("muscle_map.html")
        out.writeText(html)
        val covered = (BodyShapes.front.muscles + BodyShapes.back.muscles).map { it.muscle }.toSet()
        assertTrue("every muscle needs a region: missing ${Muscle.entries - covered}", covered.containsAll(Muscle.entries))
    }
}
