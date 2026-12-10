package com.naryzach.ironlog.ui.figure

import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.ExerciseSeed
import com.naryzach.ironlog.data.Muscle
import com.naryzach.ironlog.data.db.ExerciseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/**
 * Development aid and safety net for the cartoon demos.
 *
 *  - writePreviewPage: every variant's key frames as SVG in app/build/previews/figures.html.
 *  - writeFocusPage: the variants named in app/build/previews/focus.txt (one per line, "key" or "key:FRONT"), as larger
 *    multi-frame strips with a 10-unit grid, in figures_focus.html. Edit focus.txt, run this test, open the page.
 *  - the remaining tests enforce that limbs never stretch, nothing leaves the canvas or sinks into the floor, and that
 *    animation keys referenced by exercises exist.
 */
class FigurePreviewTest {
    private fun color(role: Role) = when (role) {
        Role.BODY -> "#2b2f3a"
        Role.BODY_FAR -> "#9aa0ad"
        Role.ACCENT -> "#e5484d"
        Role.ACCENT_FAR -> "#f0a0a3"
        Role.SECONDARY -> "#f5a524"
        Role.SECONDARY_FAR -> "#f7cc7f"
        Role.PROP -> "#64748b"
        Role.PROP_SOFT -> "#cbd5e1"
        Role.GROUND -> "#b8b0a8"
    }

    private fun n(v: Float) = String.format(Locale.US, "%.2f", v)

    private fun svg(prims: List<Prim>, size: Int, grid: Boolean = false): String = buildString {
        append("""<svg viewBox="0 0 100 100" width="$size" height="$size" style="background:#fffdfb;border:1px solid #eadfd5">""")
        if (grid) for (g in 10..90 step 10) {
            append("""<line x1="$g" y1="0" x2="$g" y2="100" stroke="#efe6dc" stroke-width="0.25"/><line x1="0" y1="$g" x2="100" y2="$g" stroke="#efe6dc" stroke-width="0.25"/>""")
        }
        for (p in prims) when (p) {
            is Prim.Seg -> append("""<line x1="${n(p.a.x)}" y1="${n(p.a.y)}" x2="${n(p.b.x)}" y2="${n(p.b.y)}" stroke="${color(p.role)}" stroke-width="${n(p.width)}" stroke-linecap="round"/>""")
            is Prim.Dot -> if (p.filled)
                append("""<circle cx="${n(p.c.x)}" cy="${n(p.c.y)}" r="${n(p.r)}" fill="${color(p.role)}"/>""")
            else append("""<circle cx="${n(p.c.x)}" cy="${n(p.c.y)}" r="${n(p.r)}" fill="none" stroke="${color(p.role)}" stroke-width="${n(p.stroke)}"/>""")
            is Prim.Poly -> append("""<polygon points="${p.points.joinToString(" ") { "${n(it.x)},${n(it.y)}" }}" fill="${if (p.filled) color(p.role) else "none"}" stroke="${color(p.role)}"/>""")
        }
        append("</svg>")
    }

    /** Loop times worth looking at: each key pose, the midpoints between them, and thirds for two-pose movements. */
    private fun sampleTimes(anim: FigureAnim): List<Float> {
        val keys = FigureRenderer.keyTimes(anim)
        if (keys.size == 1) return listOf(0f)
        if (keys.size == 2) return listOf(0f, 0.25f, 0.37f, keys[1])
        val out = ArrayList<Float>()
        for (i in keys.indices) {
            out += keys[i]
            if (i < keys.lastIndex) out += (keys[i] + keys[i + 1]) / 2
        }
        return out
    }

    private fun dir() = File("build/previews").apply { mkdirs() }

    @Test
    fun writePreviewPage() {
        val cells = FigureAnimations.variants.sortedWith(compareBy({ it.key }, { it.view })).joinToString("\n") { anim ->
            val frames = FigureRenderer.keyTimes(anim).joinToString("") { svg(FigureRenderer.frame(anim, it), 110) }
            """<div style="margin:6px;font:12px sans-serif"><b>${anim.key}</b> <i>${anim.view.name.lowercase()}</i><br>$frames</div>"""
        }
        File(dir(), "figures.html").writeText("""<!doctype html><html><body style="background:#faf6f1;display:flex;flex-wrap:wrap">$cells</body></html>""")
    }

    @Test
    fun writeFocusPage() {
        val file = File(dir(), "focus.txt")
        if (!file.exists()) return
        val lines = file.readLines().map { it.trim() }
        // "#name xyz" on any line picks the output file (focus_xyz.html) so the preview pane never serves a stale page
        val pageName = lines.firstOrNull { it.startsWith("#name ") }?.removePrefix("#name ")?.trim() ?: "latest"
        val specs = lines.filter { it.isNotEmpty() && !it.startsWith("#") }
        val picked = specs.flatMap { spec ->
            val key = spec.substringBefore(':')
            val view = spec.substringAfter(':', "").takeIf { it.isNotEmpty() }?.let { FigureView.valueOf(it.uppercase()) }
            FigureAnimations.variants.filter { it.key == key && (view == null || it.view == view) }
        }
        val html = picked.joinToString("\n") { anim ->
            val frames = sampleTimes(anim).joinToString("") { svg(FigureRenderer.frame(anim, it), 185, grid = true) }
            """<div style="margin:4px 6px;font:12px sans-serif"><b>${anim.key}</b> <i>${anim.view.name.lowercase()}</i><br><div style="display:flex">$frames</div></div>"""
        }
        File(dir(), "focus_$pageName.html").writeText("""<!doctype html><html><body style="background:#faf6f1">$html</body></html>""")
    }

    @Test
    fun everySeedAnimationKeyExists() {
        val missing = ExerciseSeed.all.mapNotNull { it.animationKey }.toSet() - FigureAnimations.all.keys
        assertTrue("seed refers to unknown animation keys: $missing", missing.isEmpty())
    }

    @Test
    fun eachMovementHasAtMostOneVariantPerView() {
        val dupes = FigureAnimations.variants.groupingBy { it.key to it.view }.eachCount().filterValues { it > 1 }.keys
        assertTrue("duplicate key/view pairs: $dupes", dupes.isEmpty())
    }

    @Test
    fun limbsKeepTheirLengthThroughoutTheLoop() {
        for (anim in FigureAnimations.variants) {
            for (step in 0..40) {
                val t = step / 40f
                val pose = FigureRenderer.poseAt(anim, t)
                val j = Skeleton.solve(pose, anim.view, anim.kneeSide, anim.elbowSide, anim.seatedFront)
                fun check(a: Pt, b: Pt, len: Float, what: String) =
                    assertTrue("${anim.key}/${anim.view} t=$t $what stretched: ${a.dist(b)} vs $len", kotlin.math.abs(a.dist(b) - len) < 0.05f)
                // front-view legs with explicit knees / seated machines are deliberately foreshortened
                val stylizedLegs = anim.seatedFront || pose.kneeL != null
                if (!stylizedLegs) {
                    check(j.hipL, j.kneeL, Body.THIGH, "thigh"); check(j.kneeL, j.ankleL, Body.SHIN, "shin")
                    check(j.hipR, j.kneeR, Body.THIGH, "far thigh"); check(j.kneeR, j.ankleR, Body.SHIN, "far shin")
                }
                if (pose.elbowL == null) { check(j.shoulderL, j.elbowL, Body.UPPER_ARM, "upper arm"); check(j.elbowL, j.wristL, Body.FOREARM, "forearm") }
                if (pose.elbowR == null) { check(j.shoulderR, j.elbowR, Body.UPPER_ARM, "far upper arm"); check(j.elbowR, j.wristR, Body.FOREARM, "far forearm") }
            }
        }
    }

    /** Problems a person would see at a glance: body through the floor or off the canvas. Written to a report, asserted below. */
    private fun problems(): List<String> {
        val out = ArrayList<String>()
        for (anim in FigureAnimations.variants) {
            val seen = HashSet<String>()
            for (step in 0..60) {
                val t = step / 60f
                val j = Skeleton.solve(FigureRenderer.poseAt(anim, t), anim.view, anim.kneeSide, anim.elbowSide, anim.seatedFront)
                fun flag(msg: String) { if (seen.add(msg)) out += "${anim.key}/${anim.view.name.lowercase()}: $msg (t=${n(t)})" }
                val named = mapOf(
                    "head" to j.head, "neck" to j.neck, "pelvis" to j.pelvis,
                    "shoulderL" to j.shoulderL, "shoulderR" to j.shoulderR, "elbowL" to j.elbowL, "elbowR" to j.elbowR,
                    "wristL" to j.wristL, "wristR" to j.wristR, "hipL" to j.hipL, "hipR" to j.hipR,
                    "kneeL" to j.kneeL, "kneeR" to j.kneeR, "ankleL" to j.ankleL, "ankleR" to j.ankleR,
                    "toeL" to j.toeL, "toeR" to j.toeR,
                )
                for ((name, pt) in named) {
                    if (pt.x < 2f || pt.x > 98f || pt.y < 2f || pt.y > 98f) flag("$name off canvas at (${n(pt.x)}, ${n(pt.y)})")
                }
                // feet / hands rest ON the floor line, bodies must not sink into it
                if (j.ankleL.y > 88.2f || j.ankleR.y > 88.2f) flag("ankle below the floor (${n(maxOf(j.ankleL.y, j.ankleR.y))})")
                if (j.toeL.y > 89.0f || j.toeR.y > 89.0f) flag("toe below the floor (${n(maxOf(j.toeL.y, j.toeR.y))})")
                if (j.head.y > 89.6f - Body.HEAD_R) flag("head sinks into the floor (${n(j.head.y)})")
                if (j.pelvis.y > 89.6f - 5.5f) flag("pelvis sinks into the floor (${n(j.pelvis.y)})")
                if (j.neck.y > 89.6f - 5f) flag("neck sinks into the floor (${n(j.neck.y)})")
                if (j.wristL.y > 88.5f || j.wristR.y > 88.5f) flag("wrist below the floor (${n(maxOf(j.wristL.y, j.wristR.y))})")
                if (j.kneeL.y > 88.5f || j.kneeR.y > 88.5f) flag("knee below the floor")
                if (j.elbowL.y > 88.5f || j.elbowR.y > 88.5f) flag("elbow below the floor")
            }
        }
        return out
    }

    @Test
    fun writeProblemReport() {
        File(dir(), "figure_problems.txt").writeText(problems().joinToString("\n"))
    }

    @Test
    fun noFigureSinksIntoTheFloorOrLeavesTheCanvas() {
        val found = problems()
        assertEquals("animation geometry problems:\n" + found.joinToString("\n"), 0, found.size)
    }

    @Test
    fun everyAnimationKeyHasAnAnalyzedDemoCatalogEntry() {
        val allKeys = FigureAnimations.all.keys
        val missing = allKeys - DemoBuilder.byKey.keys
        assertTrue("animations missing from DemoBuilder catalog: $missing", missing.isEmpty())
    }

    @Test
    fun connectedMuscleColorationHighlightsPrimaryAndSecondaryParts() {
        val anim = FigureAnimations.get("bench_press")!!
        val (primParts, secParts) = FigureRenderer.partsForMuscles(
            primary = listOf(Muscle.CHEST),
            secondary = listOf(Muscle.TRICEPS, Muscle.FRONT_DELTS),
            fallback = anim.accent,
        )
        assertEquals(setOf(Part.TORSO_UPPER), primParts)
        assertEquals(setOf(Part.UPPER_ARM, Part.SHOULDER), secParts)

        val prims = FigureRenderer.frame(anim, 0.5f, primParts, secParts)
        assertTrue(prims.any { it.roleOfTest() == Role.ACCENT })
        assertTrue(prims.any { it.roleOfTest() == Role.SECONDARY })
    }

    @Test
    fun demoBuilderDynamicSynthesisPreservesGeometryInvariants() {
        val specs = listOf(
            DemoBuildSpec(DemoOrientation.SEATED, DemoMovement.CURL, DemoWeight.DUMBBELL, DemoSetup.FLAT_BENCH),
            DemoBuildSpec(DemoOrientation.SEATED, DemoMovement.PRESS, DemoWeight.DUMBBELL, DemoSetup.FLAT_BENCH, unilateral = true, preferredView = FigureView.FRONT),
            DemoBuildSpec(DemoOrientation.LYING_SUPINE, DemoMovement.PRESS, DemoWeight.KETTLEBELL, DemoSetup.FLAT_BENCH),
            DemoBuildSpec(DemoOrientation.LYING_SUPINE, DemoMovement.PRESS, DemoWeight.BARBELL, DemoSetup.RACK_SMITH),
            DemoBuildSpec(DemoOrientation.STANDING, DemoMovement.FLY_RAISE, DemoWeight.CABLE, DemoSetup.CABLE_HIGH, unilateral = true, preferredView = FigureView.FRONT),
            DemoBuildSpec(DemoOrientation.BENT_OVER, DemoMovement.ROW_PULL, DemoWeight.KETTLEBELL, DemoSetup.FLOOR_FREE),
        )
        for (spec in specs) {
            val anims = DemoBuilder.buildAnimsForSpec(spec)
            assertTrue("expected non-empty anims for $spec", anims.isNotEmpty())
            for (anim in anims) {
                for (step in 0..20) {
                    val j = Skeleton.solve(FigureRenderer.poseAt(anim, step / 20f), anim.view, anim.kneeSide, anim.elbowSide, anim.seatedFront)
                    val pts = listOf(j.head, j.neck, j.pelvis, j.shoulderL, j.shoulderR, j.wristL, j.wristR, j.ankleL, j.ankleR)
                    for (pt in pts) {
                        assertTrue("dynamic demo out of bounds ($spec): $pt", pt.x in 1f..99f && pt.y in 1f..98f)
                    }
                }
            }
        }
        val analyzed = DemoBuilder.specForExercise(
            ExerciseEntity(id = "barbell_bench_press", name = "Bench Press", equipment = Equipment.BARBELL, animationKey = "bench_press"),
        )
        assertEquals(DemoOrientation.LYING_SUPINE, analyzed.orientation)
        assertEquals(DemoMovement.PRESS, analyzed.movement)
        assertEquals(DemoWeight.BARBELL, analyzed.weight)
        assertEquals(DemoSetup.FLAT_BENCH, analyzed.setup)
    }

    private fun Prim.roleOfTest(): Role = when (this) {
        is Prim.Seg -> role
        is Prim.Dot -> role
        is Prim.Poly -> role
    }
}
