package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.ExerciseSeed
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.data.settings.ProgramStartMode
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
            ExerciseScheme.LP_3X5, "barbell_bench_press", 3, 5, settings = settings, exerciseHistory = missedHistory, previousFallback = emptyList(),
        )!!.filter { it.type == SetType.NORMAL }
        assertEquals(135.0, WeightUnit.LB.fromKg(repeated.first().weightKg), 0.1)

        // 3 consecutive misses at 135 lb -> 10% deload to 120 lb
        val threeMisses = listOf(100L, 200L, 300L).map { ts ->
            LoggedLiftSession(
                routineId = Programs.routineId(PresetProgram.STARTING_STRENGTH, "a"),
                startedAt = ts,
                sets = listOf(
                    LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(135.0), 5, true),
                    LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(135.0), 4, true),
                    LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(135.0), 4, true),
                ),
            )
        }
        val deloaded = Programs.generateSets(
            ExerciseScheme.LP_3X5, "barbell_bench_press", 3, 5,
            currentRoutineId = Programs.routineId(PresetProgram.STARTING_STRENGTH, "a"),
            settings = settings, exerciseHistory = threeMisses, previousFallback = emptyList(),
        )!!.filter { it.type == SetType.NORMAL }
        assertEquals(120.0, WeightUnit.LB.fromKg(deloaded.first().weightKg), 0.1)
    }

    @Test
    fun gzclpT2StepsDownFrom3x10To3x8To3x6AndResets() {
        val settings = AppSettings(
            unit = WeightUnit.LB,
            barWeight = 45.0,
            plates = mapOf(45.0 to 4, 25.0 to 2, 10.0 to 2, 5.0 to 2, 2.5 to 2),
        )
        val t2Id = Programs.routineId(PresetProgram.GZCLP, "a2") // Squat T2

        // Session 1: passed 3x10 @ 135 -> next should be 3x10 @ 145
        val s1 = LoggedLiftSession(t2Id, 100L, List(3) { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(135.0), 10, true) })
        val afterS1 = Programs.generateSets(
            ExerciseScheme.GZCL_T2, "barbell_back_squat", 3, 10, currentRoutineId = t2Id,
            settings = settings, exerciseHistory = listOf(s1), previousFallback = emptyList(),
        )!!.filter { it.type != SetType.WARMUP }
        assertEquals(3, afterS1.size)
        assertTrue(afterS1.all { it.reps == 10 })
        assertEquals(145.0, WeightUnit.LB.fromKg(afterS1.first().weightKg), 0.1)

        // Session 2: missed 3x10 @ 145 (9, 8, 7) -> stage drops to 3x8 @ 145
        val s2 = LoggedLiftSession(
            t2Id, 200L,
            listOf(9, 8, 7).map { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(145.0), it, true) },
        )
        val afterS2 = Programs.generateSets(
            ExerciseScheme.GZCL_T2, "barbell_back_squat", 3, 10, currentRoutineId = t2Id,
            settings = settings, exerciseHistory = listOf(s1, s2), previousFallback = emptyList(),
        )!!.filter { it.type != SetType.WARMUP }
        assertEquals(3, afterS2.size)
        assertTrue(afterS2.all { it.reps == 8 })
        assertEquals(145.0, WeightUnit.LB.fromKg(afterS2.first().weightKg), 0.1)

        // Session 3: passed 3x8 @ 145 -> stays 3x8 @ 155
        val s3 = LoggedLiftSession(t2Id, 300L, List(3) { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(145.0), 8, true) })
        // Session 4: missed 3x8 @ 155 -> drops to 3x6 @ 155
        val s4 = LoggedLiftSession(
            t2Id, 400L,
            listOf(8, 7, 6).map { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(155.0), it, true) },
        )
        val afterS4 = Programs.generateSets(
            ExerciseScheme.GZCL_T2, "barbell_back_squat", 3, 10, currentRoutineId = t2Id,
            settings = settings, exerciseHistory = listOf(s1, s2, s3, s4), previousFallback = emptyList(),
        )!!.filter { it.type != SetType.WARMUP }
        assertEquals(3, afterS4.size)
        assertTrue(afterS4.all { it.reps == 6 })
        assertEquals(155.0, WeightUnit.LB.fromKg(afterS4.first().weightKg), 0.1)

        // Session 5: missed 3x6 @ 155 -> resets back to 3x10 slightly above last passed 3x10 (135 + 10 = 145)
        val s5 = LoggedLiftSession(
            t2Id, 500L,
            listOf(6, 5, 4).map { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(155.0), it, true) },
        )
        val afterS5 = Programs.generateSets(
            ExerciseScheme.GZCL_T2, "barbell_back_squat", 3, 10, currentRoutineId = t2Id,
            settings = settings, exerciseHistory = listOf(s1, s2, s3, s4, s5), previousFallback = emptyList(),
        )!!.filter { it.type != SetType.WARMUP }
        assertEquals(3, afterS5.size)
        assertTrue(afterS5.all { it.reps == 10 })
        assertEquals(145.0, WeightUnit.LB.fromKg(afterS5.first().weightKg), 0.1)
    }

    @Test
    fun gzclpT1StepsDownFrom5x3To6x2To10x1AndResetsTo85Percent() {
        val settings = AppSettings(
            unit = WeightUnit.LB,
            barWeight = 45.0,
            plates = mapOf(45.0 to 6, 25.0 to 2, 10.0 to 2, 5.0 to 2, 2.5 to 2),
        )
        val t1Id = Programs.routineId(PresetProgram.GZCLP, "a2") // Bench T1

        // Miss 5x3+ @ 200 -> 6x2+ @ 200
        val s1 = LoggedLiftSession(t1Id, 100L, listOf(3, 3, 3, 2, 2).map { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(200.0), it, true) })
        val afterS1 = Programs.generateSets(
            ExerciseScheme.GZCL_T1, "barbell_bench_press", 5, 3, currentRoutineId = t1Id,
            settings = settings, exerciseHistory = listOf(s1), previousFallback = emptyList(),
        )!!.filter { it.type != SetType.WARMUP }
        assertEquals(6, afterS1.size)
        assertTrue(afterS1.all { it.reps == 2 })
        assertEquals(SetType.FAILURE, afterS1.last().type)
        assertEquals(200.0, WeightUnit.LB.fromKg(afterS1.first().weightKg), 0.1)

        // Miss 6x2+ @ 200 -> 10x1+ @ 200
        val s2 = LoggedLiftSession(t1Id, 200L, listOf(2, 2, 2, 2, 1, 1).map { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(200.0), it, true) })
        val afterS2 = Programs.generateSets(
            ExerciseScheme.GZCL_T1, "barbell_bench_press", 5, 3, currentRoutineId = t1Id,
            settings = settings, exerciseHistory = listOf(s1, s2), previousFallback = emptyList(),
        )!!.filter { it.type != SetType.WARMUP }
        assertEquals(10, afterS2.size)
        assertTrue(afterS2.all { it.reps == 1 })
        assertEquals(SetType.FAILURE, afterS2.last().type)
        assertEquals(200.0, WeightUnit.LB.fromKg(afterS2.first().weightKg), 0.1)

        // Miss 10x1+ @ 200 -> reset 85% (170 lb) back to 5x3+
        val s3 = LoggedLiftSession(t1Id, 300L, List(9) { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(200.0), 1, true) })
        val afterS3 = Programs.generateSets(
            ExerciseScheme.GZCL_T1, "barbell_bench_press", 5, 3, currentRoutineId = t1Id,
            settings = settings, exerciseHistory = listOf(s1, s2, s3), previousFallback = emptyList(),
        )!!.filter { it.type != SetType.WARMUP }
        assertEquals(5, afterS3.size)
        assertTrue(afterS3.all { it.reps == 3 })
        assertEquals(170.0, WeightUnit.LB.fromKg(afterS3.first().weightKg), 0.1)
    }

    @Test
    fun doubleProgressionGreyskullMadcowAndNsunsComputeExpectedSets() {
        val settings = AppSettings(
            unit = WeightUnit.LB,
            barWeight = 45.0,
            plates = mapOf(45.0 to 6, 25.0 to 2, 10.0 to 2, 5.0 to 2, 2.5 to 2),
            trainingMaxKg = mapOf("barbell_bench_press" to WeightUnit.LB.toKg(200.0)),
        )

        // Double Progression: 3x8-12 on Lateral Raise @ 20 lb
        val incomplete = listOf(
            LoggedLiftSession(null, 100L, listOf(12, 11, 10).map { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(20.0), it, true) }),
        )
        val holdWeight = Programs.generateSets(
            ExerciseScheme.DOUBLE_PROGRESSION, "lateral_raise", 3, 8, repsMax = 12,
            settings = settings, exerciseHistory = incomplete, previousFallback = emptyList(),
        )!!
        assertEquals(20.0, WeightUnit.LB.fromKg(holdWeight.first().weightKg), 0.1)
        assertEquals(11, holdWeight.first().reps) // pushes reps toward 12

        val toppedOut = listOf(
            LoggedLiftSession(null, 100L, List(3) { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(20.0), 12, true) }),
        )
        val bumpWeight = Programs.generateSets(
            ExerciseScheme.DOUBLE_PROGRESSION, "lateral_raise", 3, 8, repsMax = 12,
            settings = settings, exerciseHistory = toppedOut, previousFallback = emptyList(),
        )!!
        assertEquals(25.0, WeightUnit.LB.fromKg(bumpWeight.first().weightKg), 0.1)
        assertEquals(8, bumpWeight.first().reps) // resets reps to bottom of range

        // Greyskull LP: 10+ AMRAP earns double increment (100 + 10 = 110); miss deloads 10% (90)
        val gslpDouble = Programs.generateSets(
            ExerciseScheme.GSLP_AMRAP, "barbell_bench_press", 3, 5,
            settings = settings,
            exerciseHistory = listOf(
                LoggedLiftSession(null, 100L, listOf(5, 5, 11).map { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(100.0), it, true) }),
            ),
            previousFallback = emptyList(),
        )!!.filter { it.type != SetType.WARMUP }
        assertEquals(110.0, WeightUnit.LB.fromKg(gslpDouble.first().weightKg), 0.1)

        val gslpMiss = Programs.generateSets(
            ExerciseScheme.GSLP_AMRAP, "barbell_bench_press", 3, 5,
            settings = settings,
            exerciseHistory = listOf(
                LoggedLiftSession(null, 100L, listOf(5, 5, 4).map { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(100.0), it, true) }),
            ),
            previousFallback = emptyList(),
        )!!.filter { it.type != SetType.WARMUP }
        assertEquals(90.0, WeightUnit.LB.fromKg(gslpMiss.first().weightKg), 0.1)

        // nSuns T2 Close-Grip Bench maps from Bench Press TM (200 lb -> 50/60/70% = 100/120/140)
        val nsunsT2 = Programs.generateSets(
            ExerciseScheme.NSUNS_T2, "close_grip_bench_press", 8, 3, repsMax = 8,
            settings = settings, exerciseHistory = emptyList(), previousFallback = emptyList(),
        )!!
        assertEquals(8, nsunsT2.size)
        assertEquals(100.0, WeightUnit.LB.fromKg(nsunsT2[0].weightKg), 0.1)
        assertEquals(120.0, WeightUnit.LB.fromKg(nsunsT2[1].weightKg), 0.1)
        assertEquals(140.0, WeightUnit.LB.fromKg(nsunsT2[2].weightKg), 0.1)
    }

    @Test
    fun programSwitchModesSeedDayOneAndIgnoreOldStalls() {
        val gzclT1Id = Programs.routineId(PresetProgram.GZCLP, "a2")
        val oldStalledHistory = listOf(
            // Old GZCLP run stuck in 10x1+ before the program switch at t = 1_000L
            LoggedLiftSession(
                routineId = gzclT1Id,
                startedAt = 500L,
                sets = List(10) { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(250.0), 1, true) },
            ),
        )

        // Switching in FRESH_1RM mode with a 300 lb Squat 1RM ignores the old 10x1+ stage and starts Stage 0 (5x3+) conservatively (~85% of 3RM)
        val freshSettings = AppSettings(
            unit = WeightUnit.LB,
            barWeight = 45.0,
            plates = mapOf(45.0 to 6, 25.0 to 2, 10.0 to 2, 5.0 to 2, 2.5 to 2),
            activeProgramId = PresetProgram.GZCLP.id,
            programStartedAt = 1_000L,
            programStartMode = ProgramStartMode.FRESH_1RM,
            programOneRmKg = mapOf("barbell_back_squat" to WeightUnit.LB.toKg(300.0)),
        )
        val freshDay1 = Programs.generateSets(
            scheme = ExerciseScheme.GZCL_T1,
            exerciseId = "barbell_back_squat",
            targetSets = 5,
            repsMin = 3,
            settings = freshSettings,
            exerciseHistory = oldStalledHistory,
            previousFallback = emptyList(),
            currentRoutineId = gzclT1Id,
        )!!.filter { it.type != SetType.WARMUP }
        assertEquals(5, freshDay1.size)
        assertTrue(freshDay1.all { it.reps == 3 })
        // 300 lb 1RM -> 3RM = 300 / 1.10 = 272.7 -> 85% = 231.8 -> rounded to 230 lb
        assertEquals(230.0, WeightUnit.LB.fromKg(freshDay1.first().weightKg), 0.1)

        // Switching in EQUIVALENT mode maps the same 300 lb 1RM cleanly to Stage 0 at ~95% of 3RM (~260 lb)
        val equivSettings = freshSettings.copy(programStartMode = ProgramStartMode.EQUIVALENT)
        val equivDay1 = Programs.generateSets(
            scheme = ExerciseScheme.GZCL_T1,
            exerciseId = "barbell_back_squat",
            targetSets = 5,
            repsMin = 3,
            settings = equivSettings,
            exerciseHistory = oldStalledHistory,
            previousFallback = emptyList(),
            currentRoutineId = gzclT1Id,
        )!!.filter { it.type != SetType.WARMUP }
        assertEquals(5, equivDay1.size)
        assertTrue(equivDay1.all { it.reps == 3 })
        // 300 / 1.10 * 0.95 = 259.1 -> 260 lb
        assertEquals(260.0, WeightUnit.LB.fromKg(equivDay1.first().weightKg), 0.1)

        // GZCLP equivalent starting stage (stage 1 = 6x2+)
        val equivStage1 = Programs.generateSets(
            scheme = ExerciseScheme.GZCL_T1,
            exerciseId = "barbell_back_squat",
            targetSets = 5,
            repsMin = 3,
            settings = equivSettings.copy(gzclStartT1Stage = 1),
            exerciseHistory = oldStalledHistory,
            previousFallback = emptyList(),
            currentRoutineId = gzclT1Id,
        )!!.filter { it.type != SetType.WARMUP }
        assertEquals(6, equivStage1.size)
        assertTrue(equivStage1.all { it.reps == 2 })

        // Texas Method custom Monday volume % (80% of 300 Fri = 240)
        val friId = Programs.routineId(PresetProgram.TEXAS_METHOD, "fri")
        val tmCustom = Programs.generateSets(
            scheme = ExerciseScheme.TM_MON_VOLUME,
            exerciseId = "barbell_back_squat",
            targetSets = 5,
            repsMin = 5,
            settings = freshSettings.copy(programStartedAt = 0L, texasVolumePercent = 80),
            exerciseHistory = listOf(
                LoggedLiftSession(friId, 100L, listOf(LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(300.0), 5, true))),
            ),
            previousFallback = emptyList(),
        )!!.filter { it.type == SetType.NORMAL }
        assertEquals(240.0, WeightUnit.LB.fromKg(tmCustom.first().weightKg), 0.1)

        // Double Progression non-strict advances when first set hits top reps (12, 10, 9 -> 20 + 5 = 25)
        val dpFirstSet = Programs.generateSets(
            scheme = ExerciseScheme.DOUBLE_PROGRESSION,
            exerciseId = "lateral_raise",
            targetSets = 3,
            repsMin = 8,
            repsMax = 12,
            settings = freshSettings.copy(programStartedAt = 0L, doubleProgressionStrict = false),
            exerciseHistory = listOf(
                LoggedLiftSession(null, 100L, listOf(12, 10, 9).map { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(20.0), it, true) }),
            ),
            previousFallback = emptyList(),
        )!!
        assertEquals(25.0, WeightUnit.LB.fromKg(dpFirstSet.first().weightKg), 0.1)
        assertEquals(8, dpFirstSet.first().reps)
    }
}
