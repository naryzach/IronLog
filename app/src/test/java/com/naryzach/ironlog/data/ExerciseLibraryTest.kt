package com.naryzach.ironlog.data

import com.naryzach.ironlog.ui.figure.FigureAnimations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ExerciseLibraryTest {
    private val library by lazy {
        // unit tests run with the module directory (app/) as the working directory
        ExerciseLibrary.parse(File("src/main/assets/${ExerciseLibrary.ASSET}").readText())
    }

    @Test fun `library is large and every entry is usable`() {
        assertTrue("only ${library.size} exercises parsed", library.size >= 800)
        for (e in library) {
            assertTrue("${e.id}: no steps", e.instructions.isNotBlank())
            assertTrue("${e.id}: no primary muscle", e.primaryMuscles.isNotEmpty())
            assertTrue("${e.id}: secondary repeats primary", e.secondaryMuscles.none { it in e.primaryMuscles })
            assertTrue("${e.id}: not flagged built-in", e.isBuiltIn)
        }
    }

    @Test fun `ids are unique and never collide with the curated exercises`() {
        val curated = ExerciseSeed.all.map { it.id }.toSet()
        val ids = library.map { it.id }
        assertEquals("duplicate ids", ids.size, ids.toSet().size)
        assertTrue("library id collides with a curated id", ids.none { it in curated })
        assertTrue(ids.all { it.startsWith("x_") })
    }

    @Test fun `no two exercises share a name`() {
        // the same name on two rows is confusing even when the equipment differs, so the library tool renames those
        val names = (ExerciseSeed.all + library).map { it.name.trim().lowercase() }
        val dupes = names.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        assertTrue("duplicate exercise names: $dupes", dupes.isEmpty())
    }

    @Test fun `every demo animation the library asks for exists`() {
        val missing = library.mapNotNull { it.animationKey }.toSet() - FigureAnimations.all.keys
        assertTrue("library refers to unknown animation keys: $missing", missing.isEmpty())
    }

    @Test fun `report demo coverage`() {
        val strength = library.filter { it.trackType != TrackType.DURATION }
        val covered = strength.count { it.animationKey != null }
        println("demo coverage: $covered of ${strength.size} non-timed library exercises (${100 * covered / strength.size}%)")
        val timed = library.filter { it.trackType == TrackType.DURATION }
        println("timed (stretches, holds, cardio): ${timed.count { it.animationKey != null }} of ${timed.size} have a demo")
        val dir = File("build/previews").apply { mkdirs() }
        dir.resolve("uncovered.txt").writeText(library.filter { it.animationKey == null }.joinToString("\n") { "${it.name} [${it.trackType}]" })
        // every assignment, for eyeballing: name | equipment | muscles | demo
        dir.resolve("assignments.txt").writeText(
            library.sortedBy { it.animationKey ?: "~" }
                .joinToString("\n") { "${it.animationKey ?: "-"}\t${it.name}\t${it.equipment}\t${it.primaryMuscles.joinToString(",")}" },
        )
    }
}
