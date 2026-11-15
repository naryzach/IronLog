package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.ExerciseSeed
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgramsTest {

    @Test
    fun allPresetProgramsReferenceValidSeedExercises() {
        val seedIds = ExerciseSeed.all.map { it.id }.toSet()
        for (prog in PresetProgram.entries) {
            val days = Programs.daysFor(prog)
            assertTrue("${prog.id} has no days", days.isNotEmpty())
            for (day in days) {
                val rId = Programs.routineId(prog, day.id)
                val match = Programs.lookup(rId)
                assertNotNull("Lookup failed for $rId", match)
                assertTrue("${day.id} has no exercises", day.exercises.isNotEmpty())
                for (ex in day.exercises) {
                    assertTrue("${ex.exerciseId} missing in ExerciseSeed", ex.exerciseId in seedIds)
                }
            }
        }
    }

    @Test
    fun texasMethodCalculatesNinetyPercentMondayAndPlusFivePoundFriday() {
        val settings = AppSettings(
            unit = WeightUnit.LB,
            barWeight = 45.0,
            plates = mapOf(45.0 to 6, 25.0 to 2, 10.0 to 2, 5.0 to 2, 2.5 to 2),
        )
        val friId = Programs.routineId(PresetProgram.TEXAS_METHOD, "fri")
        val history = listOf(
            LoggedLiftSession(
                routineId = friId,
                startedAt = 1_000_000L,
                sets = listOf(
                    LoggedSetSnapshot(SetType.WARMUP, WeightUnit.LB.toKg(135.0), 5, true),
                    LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(300.0), 5, true),
                ),
            ),
        )

        val monSets = Programs.generateSets(
            scheme = ExerciseScheme.TM_MON_VOLUME,
            exerciseId = "barbell_back_squat",
            targetSets = 5,
            repsMin = 5,
            settings = settings,
            exerciseHistory = history,
            previousFallback = emptyList(),
        )!!
        val monWorking = monSets.filter { it.type == SetType.NORMAL }
        assertEquals(5, monWorking.size)
        // 90% of 300 lb = 270 lb
        assertEquals(270.0, WeightUnit.LB.fromKg(monWorking.first().weightKg), 0.1)

        val friSets = Programs.generateSets(
            scheme = ExerciseScheme.TM_FRI_INTENSITY,
            exerciseId = "barbell_back_squat",
            targetSets = 1,
            repsMin = 5,
            settings = settings,
            exerciseHistory = history,
            previousFallback = emptyList(),
        )!!
        val friWorking = friSets.filter { it.type == SetType.NORMAL }
        assertEquals(1, friWorking.size)
        // 300 lb + 5 lb = 305 lb
        assertEquals(305.0, WeightUnit.LB.fromKg(friWorking.single().weightKg), 0.1)
    }

    @Test
    fun fiveThreeOneVariantsComputeCorrectTmPercentagesAndReps() {
        val squatTmKg = WeightUnit.LB.toKg(300.0)
        val settings = AppSettings(
            unit = WeightUnit.LB,
            barWeight = 45.0,
            plates = mapOf(45.0 to 6, 25.0 to 2, 10.0 to 2, 5.0 to 2, 2.5 to 2),
            trainingMaxKg = mapOf("barbell_back_squat" to squatTmKg),
            fiveThreeOneWeek = 3, // Week 3: 75/85/95%
        )

        // Classic 5/3/1 AMRAP
        val classic = Programs.generateSets(
            scheme = ExerciseScheme.W531_AMRAP,
            exerciseId = "barbell_back_squat",
            targetSets = 3,
            repsMin = 1,
            settings = settings,
            exerciseHistory = emptyList(),
            previousFallback = emptyList(),
        )!!
        val classicWork = classic.filter { it.type != SetType.WARMUP }
        assertEquals(3, classicWork.size)
        assertEquals(listOf(5, 3, 1), classicWork.map { it.reps })
        assertEquals(SetType.FAILURE, classicWork.last().type) // AMRAP set
        // 75% of 300 = 225, 85% = 255, 95% = 285
        assertEquals(225.0, WeightUnit.LB.fromKg(classicWork[0].weightKg), 0.1)
        assertEquals(255.0, WeightUnit.LB.fromKg(classicWork[1].weightKg), 0.1)
        assertEquals(285.0, WeightUnit.LB.fromKg(classicWork[2].weightKg), 0.1)

        // 5s PRO + FSL (5 reps across main sets + 5x5 @ first set 75%)
        val fsl = Programs.generateSets(
            scheme = ExerciseScheme.W531_5S_PRO_FSL,
            exerciseId = "barbell_back_squat",
            targetSets = 8,
            repsMin = 5,
            settings = settings,
            exerciseHistory = emptyList(),
            previousFallback = emptyList(),
        )!!
        val fslWork = fsl.filter { it.type != SetType.WARMUP }
        assertEquals(8, fslWork.size)
        assertTrue(fslWork.all { it.reps == 5 && it.type == SetType.NORMAL })
        assertEquals(225.0, WeightUnit.LB.fromKg(fslWork[3].weightKg), 0.1)
        assertEquals(225.0, WeightUnit.LB.fromKg(fslWork[7].weightKg), 0.1)

        // BBB Week 1: 3 main sets + 5x10 @ 50% TM (150 lb)
        val bbb = Programs.generateSets(
            scheme = ExerciseScheme.W531_BBB,
            exerciseId = "barbell_back_squat",
            targetSets = 8,
            repsMin = 5,
            settings = settings.copy(fiveThreeOneWeek = 1),
            exerciseHistory = emptyList(),
            previousFallback = emptyList(),
        )!!
        val bbbWork = bbb.filter { it.type != SetType.WARMUP }
        assertEquals(8, bbbWork.size)
        assertEquals(150.0, WeightUnit.LB.fromKg(bbbWork[3].weightKg), 0.1)
        assertEquals(10, bbbWork[3].reps)
    }

    @Test
    fun startingStrengthAdvancesOnlyWhenAllTargetRepsCompleted() {
        val settings = AppSettings(
            unit = WeightUnit.LB,
            barWeight = 45.0,
            plates = mapOf(45.0 to 4, 25.0 to 2, 10.0 to 2, 5.0 to 2, 2.5 to 2),
        )
        val passedHistory = listOf(
            LoggedLiftSession(
                routineId = Programs.routineId(PresetProgram.STARTING_STRENGTH, "a"),
                startedAt = 100L,
                sets = List(3) { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(135.0), 5, true) },
            ),
        )
        val advanced = Programs.generateSets(
            ExerciseScheme.LP_3X5, "barbell_bench_press", 3, 5, settings, passedHistory, emptyList(),
        )!!.filter { it.type == SetType.NORMAL }
        assertEquals(140.0, WeightUnit.LB.fromKg(advanced.first().weightKg), 0.1)

        val missedHistory = listOf(
            LoggedLiftSession(
                routineId = Programs.routineId(PresetProgram.STARTING_STRENGTH, "a"),
                startedAt = 100L,
                sets = listOf(
                    LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(135.0), 5, true),
                    LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(135.0), 4, true),
                    LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(135.0), 4, true),
                ),
            ),
        )
        val repeated = Programs.generateSets(
            ExerciseScheme.LP_3X5, "barbell_bench_press", 3, 5, settings, missedHistory, emptyList(),
        )!!.filter { it.type == SetType.NORMAL }
        assertEquals(135.0, WeightUnit.LB.fromKg(repeated.first().weightKg), 0.1)
    }
}
