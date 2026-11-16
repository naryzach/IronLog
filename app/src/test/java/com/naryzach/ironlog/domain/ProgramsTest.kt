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

    @Test
    fun canonicalWarmupsFollowProgramProtocolsAndDeduplicateLightWeights() {
        val settings = AppSettings(
            unit = WeightUnit.LB,
            barWeight = 45.0,
            plates = mapOf(45.0 to 6, 25.0 to 2, 10.0 to 2, 5.0 to 2, 2.5 to 2),
            trainingMaxKg = mapOf(
                "barbell_back_squat" to WeightUnit.LB.toKg(300.0),
                "conventional_deadlift" to WeightUnit.LB.toKg(400.0),
            ),
            fiveThreeOneWeek = 3,
        )

        // Starting Strength Squat @ 200 lb -> [45x5, 90x5, 130x3, 170x2] + working 200
        val ssSquatId = Programs.routineId(PresetProgram.STARTING_STRENGTH, "a")
        val ssSquat = Programs.generateSets(
            ExerciseScheme.LP_3X5, "barbell_back_squat", 3, 5, settings,
            exerciseHistory = listOf(LoggedLiftSession(ssSquatId, 100L, List(3) { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(195.0), 5, true) })),
            previousFallback = emptyList(), currentRoutineId = ssSquatId,
        )!!
        val ssSquatWarmups = ssSquat.filter { it.type == SetType.WARMUP }
        assertEquals(listOf(45.0, 90.0, 130.0, 170.0), ssSquatWarmups.map { WeightUnit.LB.fromKg(it.weightKg) })
        assertEquals(listOf(5, 5, 3, 2), ssSquatWarmups.map { it.reps })

        // Starting Strength Deadlift @ 300 lb -> skips empty bar, [135x5, 195x3, 255x2]
        val ssDl = Programs.generateSets(
            ExerciseScheme.LP_3X5, "conventional_deadlift", 1, 5, settings,
            exerciseHistory = listOf(LoggedLiftSession(ssSquatId, 100L, listOf(LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(290.0), 5, true)))),
            previousFallback = emptyList(), currentRoutineId = ssSquatId,
        )!!
        val ssDlWarmups = ssDl.filter { it.type == SetType.WARMUP }
        assertEquals(listOf(135.0, 195.0, 255.0), ssDlWarmups.map { WeightUnit.LB.fromKg(it.weightKg) })
        assertEquals(listOf(5, 3, 2), ssDlWarmups.map { it.reps })

        // Light novice weight (45 lb bar) -> zero duplicate bar warm-ups; 65 lb -> [45x5, 55x2]
        val ssEmptyBar = Programs.generateSets(
            ExerciseScheme.LP_5X5, "overhead_press", 5, 5, settings,
            exerciseHistory = emptyList(), previousFallback = emptyList(),
        )!!
        assertTrue(ssEmptyBar.none { it.type == SetType.WARMUP })

        val ssLight = Programs.generateSets(
            ExerciseScheme.LP_5X5, "overhead_press", 5, 5, settings,
            exerciseHistory = listOf(LoggedLiftSession(null, 100L, List(5) { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(60.0), 5, true) })),
            previousFallback = emptyList(),
        )!!
        val ssLightWarmups = ssLight.filter { it.type == SetType.WARMUP }
        assertEquals(listOf(45.0, 55.0), ssLightWarmups.map { WeightUnit.LB.fromKg(it.weightKg) })

        // Greyskull LP Bench @ 200 lb -> [45x5, 110x4, 140x3, 170x2]
        val gslp = Programs.generateSets(
            ExerciseScheme.GSLP_AMRAP, "barbell_bench_press", 3, 5, settings,
            exerciseHistory = listOf(LoggedLiftSession(null, 100L, List(3) { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(195.0), 5, true) })),
            previousFallback = emptyList(),
        )!!
        val gslpWarmups = gslp.filter { it.type == SetType.WARMUP }
        assertEquals(listOf(45.0, 110.0, 140.0, 170.0), gslpWarmups.map { WeightUnit.LB.fromKg(it.weightKg) })
        assertEquals(listOf(5, 4, 3, 2), gslpWarmups.map { it.reps })

        // GZCLP T1 Squat gets full progressive ramp vs T2 Bench gets single 60% transition warmup vs T3 gets 0
        val gzclT1 = Programs.generateSets(
            ExerciseScheme.GZCL_T1, "barbell_back_squat", 5, 3, settings,
            exerciseHistory = listOf(LoggedLiftSession(null, 100L, List(5) { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(190.0), 3, true) })),
            previousFallback = emptyList(),
        )!!
        assertEquals(4, gzclT1.count { it.type == SetType.WARMUP })

        val gzclT2 = Programs.generateSets(
            ExerciseScheme.GZCL_T2, "barbell_bench_press", 3, 10, settings,
            exerciseHistory = listOf(LoggedLiftSession(null, 100L, List(3) { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(195.0), 10, true) })),
            previousFallback = emptyList(),
        )!!
        val gzclT2Warmups = gzclT2.filter { it.type == SetType.WARMUP }
        assertEquals(1, gzclT2Warmups.size)
        assertEquals(120.0, WeightUnit.LB.fromKg(gzclT2Warmups.single().weightKg), 0.1)

        val gzclT3 = Programs.generateSets(
            ExerciseScheme.GZCL_T3, "lat_pulldown", 3, 15, settings,
            exerciseHistory = listOf(LoggedLiftSession(null, 100L, List(3) { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(100.0), 15, true) })),
            previousFallback = emptyList(),
        )!!
        assertTrue(gzclT3.none { it.type == SetType.WARMUP })

        // Wendler 5/3/1: 40/50/60% TM warmups on Week 3, none on Week 4 deload
        val w531Wk3 = Programs.generateSets(
            ExerciseScheme.W531_AMRAP, "barbell_back_squat", 3, 1, settings, emptyList(), emptyList(),
        )!!
        val w531Warmups = w531Wk3.filter { it.type == SetType.WARMUP }
        assertEquals(listOf(120.0, 150.0, 180.0), w531Warmups.map { WeightUnit.LB.fromKg(it.weightKg) })
        assertEquals(listOf(5, 5, 3), w531Warmups.map { it.reps })

        val w531Deload = Programs.generateSets(
            ExerciseScheme.W531_AMRAP, "barbell_back_squat", 3, 5, settings.copy(fiveThreeOneWeek = 4), emptyList(), emptyList(),
        )!!
        assertTrue(w531Deload.none { it.type == SetType.WARMUP })

        // nSuns T1 Squat (300 lb TM) ramps [45x5, 120x5, 165x3, 195x2] before 225x5 Set 1; Deadlift skips empty bar
        val nsunsSquat = Programs.generateSets(
            ExerciseScheme.NSUNS_T1, "barbell_back_squat", 9, 1, settings, emptyList(), emptyList(),
        )!!.filter { it.type == SetType.WARMUP }
        assertEquals(listOf(45.0, 120.0, 165.0, 195.0), nsunsSquat.map { WeightUnit.LB.fromKg(it.weightKg) })

        val nsunsDl = Programs.generateSets(
            ExerciseScheme.NSUNS_T1, "conventional_deadlift", 9, 1, settings, emptyList(), emptyList(),
        )!!.filter { it.type == SetType.WARMUP }
        assertEquals(listOf(160.0, 220.0, 260.0), nsunsDl.map { WeightUnit.LB.fromKg(it.weightKg) })

        // Madcow 5x5 uses ramped working sets as its built-in warm-up (no extra WARMUP sets)
        val madcow = Programs.generateSets(
            ExerciseScheme.MADCOW_MON, "barbell_back_squat", 5, 5, settings,
            exerciseHistory = listOf(LoggedLiftSession(null, 100L, List(5) { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(250.0), 5, true) })),
            previousFallback = emptyList(),
        )!!
        assertEquals(5, madcow.size)
        assertTrue(madcow.none { it.type == SetType.WARMUP })
    }

    @Test
    fun catalogSupportsCustomModifiedAndRemovedPrograms() {
        val customDays = listOf(
            PresetDay(
                id = "upper",
                name = "Upper Day",
                notes = "",
                exercises = listOf(PresetExercise("barbell_bench_press", 3, 5, 8, 120, ExerciseScheme.DOUBLE_PROGRESSION)),
            ),
        )
        val overrides = listOf(
            com.naryzach.ironlog.data.db.ProgramEntity(
                id = "prog_custom_ul",
                name = "My Custom Program",
                groupName = "Custom",
                summary = "Upper/Lower custom",
                daysJson = Programs.encodeDays(customDays),
                isBuiltIn = false,
                isRemoved = false,
            ),
            com.naryzach.ironlog.data.db.ProgramEntity(
                id = PresetProgram.STARTING_STRENGTH.id,
                name = "Modified SS",
                groupName = "Linear progression",
                summary = "Customized",
                daysJson = Programs.encodeDays(customDays),
                isBuiltIn = true,
                isRemoved = false,
            ),
            com.naryzach.ironlog.data.db.ProgramEntity(
                id = PresetProgram.MADCOW_5X5.id,
                name = PresetProgram.MADCOW_5X5.label,
                groupName = PresetProgram.MADCOW_5X5.group,
                summary = PresetProgram.MADCOW_5X5.summary,
                daysJson = "[]",
                isBuiltIn = true,
                isRemoved = true,
            ),
        )
        val visible = Programs.catalog(overrides)
        assertTrue(visible.any { it.id == "prog_custom_ul" && !it.isBuiltIn })
        assertTrue(visible.any { it.id == PresetProgram.STARTING_STRENGTH.id && it.isModified && it.label == "Modified SS" })
        assertTrue(visible.none { it.id == PresetProgram.MADCOW_5X5.id })

        val lookup = Programs.lookup(Programs.routineId("prog_custom_ul", "upper"), overrides)
        assertEquals("My Custom Program", lookup?.first?.label)
        assertEquals("Upper Day", lookup?.second?.name)
    }

    @Test
    fun customSubroutinesSwitchOnMissAndReset() {
        val settings = AppSettings(
            unit = WeightUnit.LB,
            barWeight = 45.0,
            plates = mapOf(45.0 to 6, 25.0 to 2, 10.0 to 2, 5.0 to 2, 2.5 to 2),
        )
        val routineId = Programs.routineId("prog_custom_stages", "day_1")
        val customEx = PresetExercise(
            exerciseId = "barbell_bench_press",
            targetSets = 4,
            repsMin = 4,
            repsMax = 4,
            restSeconds = 180,
            scheme = ExerciseScheme.DOUBLE_PROGRESSION,
            stages = listOf(
                ProgramStage("4×4+", 4, 4, 4, lastSetAmrap = true, advanceTrigger = StageAdvanceTrigger.ON_FAIL),
                ProgramStage("5×2+", 5, 2, 2, lastSetAmrap = true, advanceTrigger = StageAdvanceTrigger.ON_FAIL),
                ProgramStage("8×1+", 8, 1, 1, lastSetAmrap = true, advanceTrigger = StageAdvanceTrigger.ON_FAIL),
            ),
            finalStageResetPercent = 80,
            scopeToRoutineDay = true,
        )

        // Pass 4x4 @ 200 -> stays on Stage 0 (4x4+) @ 205
        val s1 = LoggedLiftSession(routineId, 100L, List(4) { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(200.0), 4, true) })
        val afterPass = Programs.generateSets(customEx, currentRoutineId = routineId, settings = settings, exerciseHistory = listOf(s1), previousFallback = emptyList())!!
            .filter { it.type != SetType.WARMUP }
        assertEquals(4, afterPass.size)
        assertTrue(afterPass.all { it.reps == 4 })
        assertEquals(SetType.FAILURE, afterPass.last().type)
        assertEquals(205.0, WeightUnit.LB.fromKg(afterPass.first().weightKg), 0.1)

        // Miss 4x4 @ 205 -> switches to Stage 1 (5x2+) @ 205
        val s2 = LoggedLiftSession(routineId, 200L, listOf(4, 4, 3, 3).map { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(205.0), it, true) })
        val stage1 = Programs.generateSets(customEx, currentRoutineId = routineId, settings = settings, exerciseHistory = listOf(s1, s2), previousFallback = emptyList())!!
            .filter { it.type != SetType.WARMUP }
        assertEquals(5, stage1.size)
        assertTrue(stage1.all { it.reps == 2 })
        assertEquals(205.0, WeightUnit.LB.fromKg(stage1.first().weightKg), 0.1)

        // Miss 5x2 @ 205 -> switches to Stage 2 (8x1+) @ 205
        val s3 = LoggedLiftSession(routineId, 300L, listOf(2, 2, 2, 1, 1).map { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(205.0), it, true) })
        val stage2 = Programs.generateSets(customEx, currentRoutineId = routineId, settings = settings, exerciseHistory = listOf(s1, s2, s3), previousFallback = emptyList())!!
            .filter { it.type != SetType.WARMUP }
        assertEquals(8, stage2.size)
        assertTrue(stage2.all { it.reps == 1 })
        assertEquals(205.0, WeightUnit.LB.fromKg(stage2.first().weightKg), 0.1)

        // Miss 8x1 @ 205 -> resets to Stage 0 (4x4+) @ 80% (~165 lb)
        val s4 = LoggedLiftSession(routineId, 400L, List(7) { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(205.0), 1, true) })
        val reset = Programs.generateSets(customEx, currentRoutineId = routineId, settings = settings, exerciseHistory = listOf(s1, s2, s3, s4), previousFallback = emptyList())!!
            .filter { it.type != SetType.WARMUP }
        assertEquals(4, reset.size)
        assertTrue(reset.all { it.reps == 4 })
        assertEquals(165.0, WeightUnit.LB.fromKg(reset.first().weightKg), 0.1)
    }

    @Test
    fun strongLiftsSwitchesFrom5x5To3x5AfterThreeStalls() {
        val settings = AppSettings(
            unit = WeightUnit.LB,
            barWeight = 45.0,
            plates = mapOf(45.0 to 6, 25.0 to 2, 10.0 to 2, 5.0 to 2, 2.5 to 2),
        )
        val squatEx = Programs.daysFor(PresetProgram.STRONGLIFTS_5X5).first().exercises.first { it.exerciseId == "barbell_back_squat" }
        val rA = Programs.routineId(PresetProgram.STRONGLIFTS_5X5, "a")
        val rB = Programs.routineId(PresetProgram.STRONGLIFTS_5X5, "b")

        val miss1 = LoggedLiftSession(rA, 100L, listOf(5, 5, 4, 4, 4).map { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(225.0), it, true) })
        val miss2 = LoggedLiftSession(rB, 200L, listOf(5, 5, 5, 4, 3).map { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(225.0), it, true) })
        val still5x5 = Programs.generateSets(squatEx, currentRoutineId = rA, settings = settings, exerciseHistory = listOf(miss1, miss2), previousFallback = emptyList())!!
            .filter { it.type != SetType.WARMUP }
        assertEquals(5, still5x5.size)
        assertEquals(225.0, WeightUnit.LB.fromKg(still5x5.first().weightKg), 0.1)

        // 3rd consecutive stall at 225 lb -> automatically switches subroutine to 3x5 @ 90% (205 lb)
        val miss3 = LoggedLiftSession(rA, 300L, listOf(5, 5, 5, 4, 4).map { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(225.0), it, true) })
        val switchedTo3x5 = Programs.generateSets(squatEx, currentRoutineId = rB, settings = settings, exerciseHistory = listOf(miss1, miss2, miss3), previousFallback = emptyList())!!
            .filter { it.type != SetType.WARMUP }
        assertEquals(3, switchedTo3x5.size)
        assertTrue(switchedTo3x5.all { it.reps == 5 })
        assertEquals(205.0, WeightUnit.LB.fromKg(switchedTo3x5.first().weightKg), 0.1)
    }

    @Test
    fun fiveThreeOneWaveAutoAdvancesWeeksAndBumpsTrainingMaxAfterCycle() {
        val squatTmKg = WeightUnit.LB.toKg(300.0)
        val settings = AppSettings(
            unit = WeightUnit.LB,
            barWeight = 45.0,
            plates = mapOf(45.0 to 6, 25.0 to 2, 10.0 to 2, 5.0 to 2, 2.5 to 2),
            trainingMaxKg = mapOf("barbell_back_squat" to squatTmKg),
            fiveThreeOneWeek = 1,
        )
        val squatDayId = Programs.routineId(PresetProgram.FIVE_THREE_ONE_CLASSIC, "squat")
        val squatEx = Programs.daysFor(PresetProgram.FIVE_THREE_ONE_CLASSIC)
            .first { it.id == "squat" }.exercises.first { it.exerciseId == "barbell_back_squat" }

        // Session 0 -> Week 1 (65/75/85% of 300 = 195/225/255)
        val wk1 = Programs.generateSets(squatEx, currentRoutineId = squatDayId, settings = settings, exerciseHistory = emptyList(), previousFallback = emptyList())!!
            .filter { it.type != SetType.WARMUP }
        assertEquals(listOf(5, 5, 5), wk1.map { it.reps })
        assertEquals(listOf(195.0, 225.0, 255.0), wk1.map { WeightUnit.LB.fromKg(it.weightKg) })

        // After 1 logged session -> automatically switches to Week 2 (70/80/90% of 300 = 210/240/270, 3/3/3+)
        val hist1 = listOf(LoggedLiftSession(squatDayId, 100L, List(3) { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(255.0), 8, true) }))
        val wk2 = Programs.generateSets(squatEx, currentRoutineId = squatDayId, settings = settings, exerciseHistory = hist1, previousFallback = emptyList())!!
            .filter { it.type != SetType.WARMUP }
        assertEquals(listOf(3, 3, 3), wk2.map { it.reps })
        assertEquals(listOf(210.0, 240.0, 270.0), wk2.map { WeightUnit.LB.fromKg(it.weightKg) })

        // After full 4-week cycle -> wraps back to Week 1 with +10 lb lower-body TM (310 lb -> 65/75/85% = 200/235/265)
        val hist4 = (1L..4L).map { wk ->
            LoggedLiftSession(squatDayId, wk * 100L, List(3) { LoggedSetSnapshot(SetType.NORMAL, WeightUnit.LB.toKg(250.0), 5, true) })
        }
        val resolvedNextTm = Programs.resolvePresetTrainingMaxKg(squatEx, settings, hist4, currentRoutineId = squatDayId)!!
        assertEquals(310.0, WeightUnit.LB.fromKg(resolvedNextTm), 0.1)
        val cycle2Wk1 = Programs.generateSets(squatEx, currentRoutineId = squatDayId, settings = settings, exerciseHistory = hist4, previousFallback = emptyList())!!
            .filter { it.type != SetType.WARMUP }
        assertEquals(listOf(5, 5, 5), cycle2Wk1.map { it.reps })
        assertEquals(listOf(200.0, 235.0, 265.0), cycle2Wk1.map { WeightUnit.LB.fromKg(it.weightKg) })
    }

    @Test
    fun customPercentPlanAndCategoryRoundTripAndResolveTrainingMax() {
        val settings = AppSettings(
            unit = WeightUnit.LB,
            barWeight = 45.0,
            plates = mapOf(45.0 to 6, 25.0 to 2, 10.0 to 2, 5.0 to 2, 2.5 to 2),
            trainingMaxKg = mapOf("barbell_bench_press" to WeightUnit.LB.toKg(200.0)),
        )
        val customPctExercise = PresetExercise(
            exerciseId = "barbell_bench_press",
            targetSets = 3,
            repsMin = 5,
            repsMax = 5,
            restSeconds = 180,
            scheme = ExerciseScheme.ASSISTANCE,
            setPlan = "W:50%TM:5;N:75%TM:5;N:85%TM:3;F:95%TM:1",
        )
        assertTrue(customPctExercise.usesTrainingMax)
        val resolvedTm = Programs.resolvePresetTrainingMaxKg(customPctExercise, settings, emptyList())
        assertEquals(200.0, WeightUnit.LB.fromKg(resolvedTm!!), 0.1)

        val generated = Programs.generateSets(customPctExercise, settings = settings, exerciseHistory = emptyList(), previousFallback = emptyList())!!
        assertEquals(4, generated.size)
        assertEquals(SetType.WARMUP, generated[0].type)
        assertEquals(100.0, WeightUnit.LB.fromKg(generated[0].weightKg), 0.1)
        assertEquals(150.0, WeightUnit.LB.fromKg(generated[1].weightKg), 0.1)
        assertEquals(170.0, WeightUnit.LB.fromKg(generated[2].weightKg), 0.1)
        assertEquals(SetType.FAILURE, generated[3].type)
        assertEquals(190.0, WeightUnit.LB.fromKg(generated[3].weightKg), 0.1)

        // Custom category ("Powerbuilding") + full PresetExercise stage fields round-trip via JSON
        val customProgram = com.naryzach.ironlog.data.db.ProgramEntity(
            id = "prog_powerbuild",
            name = "My Powerbuilding",
            groupName = "Powerbuilding",
            summary = "Bench % TM + staged squat",
            daysJson = Programs.encodeDays(
                listOf(PresetDay("d1", "Day 1", "", listOf(customPctExercise))),
            ),
            isBuiltIn = false,
            isRemoved = false,
        )
        val visible = Programs.catalog(listOf(customProgram))
        val grouped = visible.groupBy { it.group }
        assertTrue("Powerbuilding" in grouped.keys)
        val decodedEx = grouped["Powerbuilding"]!!.single().days.single().exercises.single()
        assertEquals("W:50%TM:5;N:75%TM:5;N:85%TM:3;F:95%TM:1", decodedEx.setPlan)
    }
}
