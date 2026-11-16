package com.naryzach.ironlog.data

import com.naryzach.ironlog.data.ExerciseLibrary
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.io.Csv
import com.naryzach.ironlog.data.io.CsvImporter
import com.naryzach.ironlog.data.io.ExerciseGuesser
import com.naryzach.ironlog.data.io.ExerciseMatcher
import com.naryzach.ironlog.ui.figure.FigureAnimations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The shape of a Strong app export: semicolon separated, quoted text, per-row weight unit, "1h 5m" durations. */
class StrongImportTest {
    private val sample = """Date;Workout Name;Exercise Name;Set Order;Weight;Weight Unit;Reps;RPE;Distance;Distance Unit;Seconds;Notes;Workout Notes;Workout Duration
2017-03-08 15:00:00;"From Notes";"Squat (Barbell)";1;45;lbs;5;;;;0;"Hurt back";"";1h
2017-03-08 15:00:00;"From Notes";"Squat (Barbell)";2;130;lbs;5;;;;0;;;1h
2024-01-08 14:50:03;"Evening";"Running (Treadmill)";1;;;;;1;mi.;600;;;"1h 5m"
2024-01-08 14:50:03;"Evening";"Pull Up";1;0;;8;9.5;;;0;;;45m
"""

    @Test fun semicolonFileParsesIntoFourteenColumns() {
        val rows = Csv.parse(sample)
        assertEquals(5, rows.size)
        assertTrue(rows.all { it.size == 14 })
        assertEquals("From Notes", rows[1][1])
        assertEquals("Hurt back", rows[1][11])
        assertEquals("", rows[2][11])
        assertEquals("1h 5m", rows[3][13])
        assertEquals("9.5", rows[4][7])
    }

    @Test fun libraryMatchesStrongStyleNames() {
        val m = ExerciseMatcher(ExerciseSeed.all)
        assertEquals("barbell_bench_press", m.match("Bench Press (Barbell)")?.id)
        assertEquals("barbell_back_squat", m.match("Squat (Barbell)")?.id)
        assertEquals("conventional_deadlift", m.match("Deadlift (Barbell)")?.id)
        assertEquals("overhead_press", m.match("Overhead Press (Barbell)")?.id)
        assertEquals("barbell_curl", m.match("Bicep Curl (Barbell)")?.id)
        assertEquals("dumbbell_curl", m.match("Bicep Curl (Dumbbell)")?.id)
        assertEquals("lat_pulldown", m.match("Lat Pulldown (Cable)")?.id)
        assertEquals("triceps_pushdown", m.match("Triceps Pushdown (Cable - Straight Bar)")?.id)
        assertEquals("pull_up", m.match("Pull Up (Assisted)")?.id)
        assertEquals("barbell_row", m.match("Bent Over Row (Barbell)")?.id)
        assertEquals("hip_thrust", m.match("Hip Thrust (Barbell)")?.id)
        assertNull(m.match("Squat (Bodyweight)")) // a different exercise: it becomes its own entry
    }

    @Test fun guesserGivesImportedExercisesMusclesAndADemo() {
        fun g(name: String) = ExerciseGuesser.guess(name)
        assertEquals(listOf(Muscle.BICEPS), g("Zottman Curls").primary)
        assertEquals("biceps_curl", g("Incline Curl (Dumbbell)").animationKey)
        assertEquals(listOf(Muscle.LATS), g("Lat Pushdown (Cable)").primary)           // not triceps
        assertEquals(listOf(Muscle.TRICEPS), g("Triceps Extension (Cable)").primary)
        assertEquals(listOf(Muscle.CALVES), g("Calf Press on Leg Press").primary)      // calf before leg press
        assertEquals(listOf(Muscle.ABS), g("Flutter Kicks").primary)
        assertEquals(listOf(Muscle.OBLIQUES), g("Oblique Crunch").primary)
        assertEquals(listOf(Muscle.OBLIQUES), g("Side Plank").primary)
        assertEquals(listOf(Muscle.REAR_DELTS), g("Reverse Fly (Cable)").primary)
        assertEquals(listOf(Muscle.CHEST), g("Chest Fly (Band)").primary)
        assertTrue(g("Running").timed && g("Running").primary.isEmpty())
        assertTrue(g("Stretching").timed)
        assertEquals(emptyList<Muscle>(), g("Totally Unknown Move").primary)
    }

    @Test fun everyGuessedAnimationExists() {
        val names = listOf(
            "Zottman Curls", "Incline Curl (Dumbbell)", "Lat Pushdown (Cable)", "Triceps Extension (Cable)", "Calf Press on Leg Press",
            "Flutter Kicks", "Oblique Crunch", "Side Plank", "Reverse Fly (Cable)", "Chest Fly (Band)", "Incline Chest Press (Machine)",
            "Seated Row (Machine)", "Bent Over One Arm Row (Dumbbell)", "Step-up", "Glute Bridge", "Hip Abductor (Machine)", "Back Extension",
            "Face Pull (Cable)", "Lateral Raise (Machine)", "Front Raise (Dumbbell)", "Shrug (Dumbbell)", "Muscle Up", "Chin Up", "Bench Dip",
            "Seated Dip (Machine)", "Skullcrusher (Barbell)", "Goblet Squat (Kettlebell)", "Front Squat (Barbell)", "Sumo Deadlift (Barbell)",
            "Romanian Deadlift (Dumbbell)", "Good Morning (Barbell)", "Lying Leg Curl (Machine)", "Leg Extension (Machine)", "Lunge (Dumbbell)",
            "Push Up", "Cable Crossover", "Shoulder Press (Machine)", "Arnold Press (Dumbbell)", "Hanging Leg Raise", "Sit Up", "Plank", "Dead Bugs",
        )
        for (n in names) {
            val key = ExerciseGuesser.guess(n).animationKey ?: continue
            assertTrue("'$n' guesses animation '$key' which doesn't exist", key in FigureAnimations.all)
        }
    }

    @Test fun csvImporterParsesSetTypesFromOrderAndTypeColumns() {
        fun p(type: String, order: String) = CsvImporter.parseType(type, order)

        // Warmup variants from Strong, Hevy, FitNotes
        assertEquals(SetType.WARMUP, p("", "W"))
        assertEquals(SetType.WARMUP, p("", "w"))
        assertEquals(SetType.WARMUP, p("", "WU"))
        assertEquals(SetType.WARMUP, p("", "1W"))
        assertEquals(SetType.WARMUP, p("", "W1"))
        assertEquals(SetType.WARMUP, p("", "2W"))
        assertEquals(SetType.WARMUP, p("warmup", "1"))
        assertEquals(SetType.WARMUP, p("Warm Up", ""))
        assertEquals(SetType.WARMUP, p("warm-up", ""))
        assertEquals(SetType.WARMUP, p("w", ""))

        // Drop set variants
        assertEquals(SetType.DROP, p("", "D"))
        assertEquals(SetType.DROP, p("", "d"))
        assertEquals(SetType.DROP, p("", "DS"))
        assertEquals(SetType.DROP, p("", "1D"))
        assertEquals(SetType.DROP, p("", "D1"))
        assertEquals(SetType.DROP, p("drop_set", "3"))
        assertEquals(SetType.DROP, p("Drop Set", ""))
        assertEquals(SetType.DROP, p("drop", ""))

        // Failure variants
        assertEquals(SetType.FAILURE, p("", "F"))
        assertEquals(SetType.FAILURE, p("", "f"))
        assertEquals(SetType.FAILURE, p("", "FS"))
        assertEquals(SetType.FAILURE, p("", "1F"))
        assertEquals(SetType.FAILURE, p("", "F1"))
        assertEquals(SetType.FAILURE, p("failure", "4"))
        assertEquals(SetType.FAILURE, p("to failure", ""))

        // Normal sets
        assertEquals(SetType.NORMAL, p("", "1"))
        assertEquals(SetType.NORMAL, p("", "2"))
        assertEquals(SetType.NORMAL, p("normal", "1"))
        assertEquals(SetType.NORMAL, p("", ""))
    }

    @Test fun fullLibraryMatcherDoesNotConfusePlainLiftsWithBandOrChainVariants() {
        val libText = listOf("src/main/assets/exercise_library.json", "app/src/main/assets/exercise_library.json")
            .map(::File)
            .first { it.exists() }
            .readText()
        // Reverse order to prove matching never depends on SQLite row order!
        val fullCatalog = (ExerciseSeed.all + ExerciseLibrary.parse(libText)).reversed()
        val m = ExerciseMatcher(fullCatalog)

        assertEquals("barbell_back_squat", m.match("Squat (Barbell)")?.id)
        assertEquals("barbell_back_squat", m.match("Squat")?.id)
        assertEquals("barbell_bench_press", m.match("Bench Press (Barbell)")?.id)
        assertEquals("barbell_bench_press", m.match("Bench Press")?.id)
        assertEquals("conventional_deadlift", m.match("Deadlift (Barbell)")?.id)
        assertEquals("conventional_deadlift", m.match("Deadlift")?.id)
        assertEquals("x_sumo_deadlift", m.match("Sumo Deadlift (Barbell)")?.id)
        assertEquals("x_sumo_deadlift", m.match("Sumo Deadlift")?.id)
        assertEquals("x_box_squat", m.match("Box Squat")?.id)
        assertEquals("pull_up", m.match("Pull Up")?.id)
        assertEquals("pull_up", m.match("Pull Up (Assisted)")?.id)
        assertEquals("band_chest_fly", m.match("Chest Fly (Band)")?.id)
        assertEquals("x_squat_with_bands", m.match("Squat with Bands")?.id)
    }
}
