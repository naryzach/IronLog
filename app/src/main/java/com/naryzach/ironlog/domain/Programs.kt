package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.data.settings.Defaults
import com.naryzach.ironlog.data.settings.PlateInventory
import kotlin.math.roundToInt

enum class PresetProgram(
    val id: String,
    val label: String,
    val group: String,
    val summary: String,
    val usesTrainingMax: Boolean = false,
) {
    STARTING_STRENGTH(
        id = "starting_strength",
        label = "Starting Strength",
        group = "Linear progression",
        summary = "3x/week A/B full-body barbell progression (+5/10 lb per session)",
    ),
    GZCLP(
        id = "gzclp",
        label = "GZCLP",
        group = "Linear progression",
        summary = "4-day Tier 1 (5x3+), Tier 2 (3x10), Tier 3 (3x15+) progression",
    ),
    TEXAS_METHOD(
        id = "texas_method",
        label = "Texas Method",
        group = "Weekly progression",
        summary = "Mon 5x5 @ 90% Fri · Wed recovery · Fri 1x5 @ +5 lb over last Friday",
    ),
    FIVE_THREE_ONE_CLASSIC(
        id = "531_classic",
        label = "5/3/1: Classic (AMRAPs)",
        group = "5/3/1",
        summary = "4-day 5/3/1 main sets (65/75/85 → 70/80/90 → 75/85/95% TM) with PR AMRAPs",
        usesTrainingMax = true,
    ),
    FIVE_THREE_ONE_BBB(
        id = "531_bbb",
        label = "5/3/1: Boring But Big (BBB)",
        group = "5/3/1",
        summary = "Main 5/3/1 sets + 5x10 supplemental @ 50% TM for hypertrophy",
        usesTrainingMax = true,
    ),
    FIVE_THREE_ONE_BEGINNERS(
        id = "531_beginners",
        label = "5/3/1: For Beginners",
        group = "5/3/1",
        summary = "3x/week two-lift days (Squat+Bench Mon/Fri, Deadlift+OHP Wed) + 5x5 FSL",
        usesTrainingMax = true,
    ),
    FIVE_THREE_ONE_FSL_5S_PRO(
        id = "531_5spro_fsl",
        label = "5/3/1: 5s PRO + FSL",
        group = "5/3/1",
        summary = "5 reps across all main sets + 5x5 First Set Last (65/70/75% TM)",
        usesTrainingMax = true,
    ),
    FIVE_THREE_ONE_1000_AWESOME(
        id = "531_1000_awesome",
        label = "5/3/1: 1000% Awesome",
        group = "5/3/1",
        summary = "3x/week full-body: 5s PRO main lift + opposing 5x5 @ 85% TM",
        usesTrainingMax = true,
    ),
}

enum class ExerciseScheme {
    LP_3X5,
    GZCL_T1,
    GZCL_T2,
    GZCL_T3,
    TM_MON_VOLUME,
    TM_WED_RECOVERY_SQUAT,
    TM_WED_RECOVERY_PRESS,
    TM_FRI_INTENSITY,
    W531_AMRAP,
    W531_5S_PRO_FSL,
    W531_AMRAP_FSL,
    W531_BBB,
    W531_5S_PRO,
    W531_OPPOSE_5X5,
    ASSISTANCE,
}

data class PresetExercise(
    val exerciseId: String,
    val targetSets: Int,
    val repsMin: Int,
    val repsMax: Int,
    val restSeconds: Int,
    val scheme: ExerciseScheme,
    val notes: String = "",
)

data class PresetDay(
    val id: String,
    val name: String,
    val notes: String,
    val exercises: List<PresetExercise>,
)

data class LoggedSetSnapshot(
    val type: SetType,
    val weightKg: Double,
    val reps: Int,
    val completed: Boolean,
)

data class LoggedLiftSession(
    val routineId: String?,
    val startedAt: Long,
    val sets: List<LoggedSetSnapshot>,
)

object Programs {

    val CORE_LIFTS: List<Pair<String, String>> = listOf(
        "barbell_back_squat" to "Squat",
        "barbell_bench_press" to "Bench Press",
        "conventional_deadlift" to "Deadlift",
        "overhead_press" to "Overhead Press",
    )

    private const val PREFIX = "preset_"

    fun routineId(program: PresetProgram, dayId: String): String = "$PREFIX${program.id}__$dayId"

    fun isPresetRoutine(routineId: String?): Boolean = routineId?.startsWith(PREFIX) == true

    fun lookup(routineId: String?): Pair<PresetProgram, PresetDay>? {
        if (routineId == null || !routineId.startsWith(PREFIX)) return null
        val rest = routineId.removePrefix(PREFIX)
        val sep = rest.indexOf("__")
        if (sep <= 0) return null
        val progId = rest.substring(0, sep)
        val dayId = rest.substring(sep + 2)
        val program = PresetProgram.entries.firstOrNull { it.id == progId } ?: return null
        val day = daysFor(program).firstOrNull { it.id == dayId } ?: return null
        return program to day
    }

    fun daysFor(program: PresetProgram): List<PresetDay> = when (program) {
        PresetProgram.STARTING_STRENGTH -> listOf(
            PresetDay(
                id = "a",
                name = "Starting Strength · Day A",
                notes = "Alternate A and B 3x/week. Add 5 lb (10 lb Deadlift) when all working reps are completed.",
                exercises = listOf(
                    PresetExercise("barbell_back_squat", 3, 5, 5, 180, ExerciseScheme.LP_3X5, "3x5 linear progression"),
                    PresetExercise("barbell_bench_press", 3, 5, 5, 180, ExerciseScheme.LP_3X5, "3x5 linear progression"),
                    PresetExercise("conventional_deadlift", 1, 5, 5, 240, ExerciseScheme.LP_3X5, "1x5 heavy working set"),
                ),
            ),
            PresetDay(
                id = "b",
                name = "Starting Strength · Day B",
                notes = "Alternate A and B 3x/week. Add 5 lb when all working reps are completed.",
                exercises = listOf(
                    PresetExercise("barbell_back_squat", 3, 5, 5, 180, ExerciseScheme.LP_3X5, "3x5 linear progression"),
                    PresetExercise("overhead_press", 3, 5, 5, 180, ExerciseScheme.LP_3X5, "3x5 linear progression"),
                    PresetExercise("barbell_row", 3, 5, 5, 150, ExerciseScheme.LP_3X5, "3x5 Pendlay / barbell row (or chin-ups)"),
                ),
            ),
        )

        PresetProgram.GZCLP -> listOf(
            PresetDay(
                id = "a1",
                name = "GZCLP · Day A1",
                notes = "T1: 5x3+ (last set AMRAP). T2: 3x10. T3: 3x15+ (last set AMRAP).",
                exercises = listOf(
                    PresetExercise("barbell_back_squat", 5, 3, 3, 180, ExerciseScheme.GZCL_T1, "T1 5x3+ (AMRAP last set)"),
                    PresetExercise("barbell_bench_press", 3, 10, 10, 120, ExerciseScheme.GZCL_T2, "T2 3x10"),
                    PresetExercise("lat_pulldown", 3, 15, 15, 90, ExerciseScheme.GZCL_T3, "T3 3x15+ (AMRAP last set)"),
                ),
            ),
            PresetDay(
                id = "b1",
                name = "GZCLP · Day B1",
                notes = "T1: 5x3+ (last set AMRAP). T2: 3x10. T3: 3x15+ (last set AMRAP).",
                exercises = listOf(
                    PresetExercise("overhead_press", 5, 3, 3, 180, ExerciseScheme.GZCL_T1, "T1 5x3+ (AMRAP last set)"),
                    PresetExercise("conventional_deadlift", 3, 10, 10, 150, ExerciseScheme.GZCL_T2, "T2 3x10"),
                    PresetExercise("dumbbell_row", 3, 15, 15, 90, ExerciseScheme.GZCL_T3, "T3 3x15+ (AMRAP last set)"),
                ),
            ),
            PresetDay(
                id = "a2",
                name = "GZCLP · Day A2",
                notes = "T1: 5x3+ (last set AMRAP). T2: 3x10. T3: 3x15+ (last set AMRAP).",
                exercises = listOf(
                    PresetExercise("barbell_bench_press", 5, 3, 3, 180, ExerciseScheme.GZCL_T1, "T1 5x3+ (AMRAP last set)"),
                    PresetExercise("barbell_back_squat", 3, 10, 10, 150, ExerciseScheme.GZCL_T2, "T2 3x10"),
                    PresetExercise("lat_pulldown", 3, 15, 15, 90, ExerciseScheme.GZCL_T3, "T3 3x15+ (AMRAP last set)"),
                ),
            ),
            PresetDay(
                id = "b2",
                name = "GZCLP · Day B2",
                notes = "T1: 5x3+ (last set AMRAP). T2: 3x10. T3: 3x15+ (last set AMRAP).",
                exercises = listOf(
                    PresetExercise("conventional_deadlift", 5, 3, 3, 210, ExerciseScheme.GZCL_T1, "T1 5x3+ (AMRAP last set)"),
                    PresetExercise("overhead_press", 3, 10, 10, 120, ExerciseScheme.GZCL_T2, "T2 3x10"),
                    PresetExercise("dumbbell_row", 3, 15, 15, 90, ExerciseScheme.GZCL_T3, "T3 3x15+ (AMRAP last set)"),
                ),
            ),
        )

        PresetProgram.TEXAS_METHOD -> listOf(
            PresetDay(
                id = "mon",
                name = "Texas Method · Mon (Volume)",
                notes = "Volume day: 5x5 @ 90% of Friday's working set.",
                exercises = listOf(
                    PresetExercise("barbell_back_squat", 5, 5, 5, 180, ExerciseScheme.TM_MON_VOLUME, "5x5 @ 90% of last Friday"),
                    PresetExercise("barbell_bench_press", 5, 5, 5, 180, ExerciseScheme.TM_MON_VOLUME, "5x5 @ 90% of last Friday"),
                    PresetExercise("barbell_row", 3, 8, 8, 120, ExerciseScheme.ASSISTANCE, "Upper back assistance"),
                ),
            ),
            PresetDay(
                id = "wed",
                name = "Texas Method · Wed (Recovery)",
                notes = "Light day: Squat 2x5 @ 80% of Monday, Overhead Press 3x5, Chins & Back Extensions.",
                exercises = listOf(
                    PresetExercise("barbell_back_squat", 2, 5, 5, 150, ExerciseScheme.TM_WED_RECOVERY_SQUAT, "2x5 @ 80% of Monday"),
                    PresetExercise("overhead_press", 3, 5, 5, 150, ExerciseScheme.TM_WED_RECOVERY_PRESS, "3x5 light/medium press"),
                    PresetExercise("chin_up", 3, 8, 12, 120, ExerciseScheme.ASSISTANCE, "3 sets body weight / weighted"),
                    PresetExercise("back_extension", 3, 10, 12, 90, ExerciseScheme.ASSISTANCE, "3x10 posterior chain"),
                ),
            ),
            PresetDay(
                id = "fri",
                name = "Texas Method · Fri (Intensity)",
                notes = "Intensity PR day: 1x5 @ +5 lb (+10 lb Deadlift) over last Friday.",
                exercises = listOf(
                    PresetExercise("barbell_back_squat", 1, 5, 5, 240, ExerciseScheme.TM_FRI_INTENSITY, "1x5 @ last Friday + increment"),
                    PresetExercise("barbell_bench_press", 1, 5, 5, 240, ExerciseScheme.TM_FRI_INTENSITY, "1x5 @ last Friday + increment"),
                    PresetExercise("conventional_deadlift", 1, 5, 5, 240, ExerciseScheme.TM_FRI_INTENSITY, "1x5 @ last Friday + increment"),
                ),
            ),
        )

        PresetProgram.FIVE_THREE_ONE_CLASSIC -> listOf(
            PresetDay("ohp", "5/3/1 Classic · OHP", "Week %TM main sets with AMRAP final set + upper push/pull.", listOf(
                PresetExercise("overhead_press", 3, 1, 5, 180, ExerciseScheme.W531_AMRAP, "5/3/1 AMRAP final set"),
                PresetExercise("chin_up", 5, 8, 12, 90, ExerciseScheme.ASSISTANCE, "50 reps total"),
                PresetExercise("chest_dip", 5, 10, 15, 90, ExerciseScheme.ASSISTANCE, "50 reps total"),
            )),
            PresetDay("dl", "5/3/1 Classic · Deadlift", "Week %TM main sets with AMRAP final set + single-leg/core.", listOf(
                PresetExercise("conventional_deadlift", 3, 1, 5, 210, ExerciseScheme.W531_AMRAP, "5/3/1 AMRAP final set"),
                PresetExercise("hanging_leg_raise", 5, 10, 15, 75, ExerciseScheme.ASSISTANCE, "50 reps total"),
                PresetExercise("barbell_row", 4, 8, 12, 90, ExerciseScheme.ASSISTANCE, "Assistance pull"),
            )),
            PresetDay("bench", "5/3/1 Classic · Bench", "Week %TM main sets with AMRAP final set + push/pull.", listOf(
                PresetExercise("barbell_bench_press", 3, 1, 5, 180, ExerciseScheme.W531_AMRAP, "5/3/1 AMRAP final set"),
                PresetExercise("dumbbell_row", 5, 10, 12, 90, ExerciseScheme.ASSISTANCE, "5x10 per arm"),
                PresetExercise("triceps_pushdown", 4, 12, 15, 75, ExerciseScheme.ASSISTANCE, "Push/arm assistance"),
            )),
            PresetDay("squat", "5/3/1 Classic · Squat", "Week %TM main sets with AMRAP final set + leg/core.", listOf(
                PresetExercise("barbell_back_squat", 3, 1, 5, 210, ExerciseScheme.W531_AMRAP, "5/3/1 AMRAP final set"),
                PresetExercise("lying_leg_curl", 5, 10, 15, 75, ExerciseScheme.ASSISTANCE, "50 reps total"),
                PresetExercise("hanging_leg_raise", 4, 10, 15, 75, ExerciseScheme.ASSISTANCE, "Core assistance"),
            )),
        )

        PresetProgram.FIVE_THREE_ONE_BBB -> listOf(
            PresetDay("ohp", "5/3/1 BBB · OHP", "Main 5/3/1 sets + 5x10 @ 50% TM + lats.", listOf(
                PresetExercise("overhead_press", 8, 5, 10, 120, ExerciseScheme.W531_BBB, "Main 5/3/1 + 5x10 @ 50% TM"),
                PresetExercise("chin_up", 5, 8, 12, 90, ExerciseScheme.ASSISTANCE, "Lat supersets"),
            )),
            PresetDay("dl", "5/3/1 BBB · Deadlift", "Main 5/3/1 sets + 5x10 @ 50% TM + abs.", listOf(
                PresetExercise("conventional_deadlift", 8, 5, 10, 150, ExerciseScheme.W531_BBB, "Main 5/3/1 + 5x10 @ 50% TM"),
                PresetExercise("hanging_leg_raise", 5, 10, 15, 75, ExerciseScheme.ASSISTANCE, "5x10-15 abs"),
            )),
            PresetDay("bench", "5/3/1 BBB · Bench", "Main 5/3/1 sets + 5x10 @ 50% TM + rows.", listOf(
                PresetExercise("barbell_bench_press", 8, 5, 10, 120, ExerciseScheme.W531_BBB, "Main 5/3/1 + 5x10 @ 50% TM"),
                PresetExercise("dumbbell_row", 5, 10, 12, 90, ExerciseScheme.ASSISTANCE, "5x10 rows"),
            )),
            PresetDay("squat", "5/3/1 BBB · Squat", "Main 5/3/1 sets + 5x10 @ 50% TM + hamstrings/abs.", listOf(
                PresetExercise("barbell_back_squat", 8, 5, 10, 150, ExerciseScheme.W531_BBB, "Main 5/3/1 + 5x10 @ 50% TM"),
                PresetExercise("hanging_leg_raise", 5, 10, 15, 75, ExerciseScheme.ASSISTANCE, "5x10-15 abs"),
            )),
        )

        PresetProgram.FIVE_THREE_ONE_BEGINNERS -> listOf(
            PresetDay("d1", "5/3/1 Beginners · Day 1", "Squat 5/3/1 + 5x5 FSL, Bench 5/3/1 + 5x5 FSL, 50-100 reps assistance.", listOf(
                PresetExercise("barbell_back_squat", 8, 5, 5, 150, ExerciseScheme.W531_AMRAP_FSL, "5/3/1 + 5x5 FSL"),
                PresetExercise("barbell_bench_press", 8, 5, 5, 120, ExerciseScheme.W531_AMRAP_FSL, "5/3/1 + 5x5 FSL"),
                PresetExercise("dumbbell_row", 4, 10, 15, 75, ExerciseScheme.ASSISTANCE, "Assistance pull"),
            )),
            PresetDay("d2", "5/3/1 Beginners · Day 2", "Deadlift 5/3/1 + 5x5 FSL, OHP 5/3/1 + 5x5 FSL, assistance.", listOf(
                PresetExercise("conventional_deadlift", 8, 5, 5, 150, ExerciseScheme.W531_AMRAP_FSL, "5/3/1 + 5x5 FSL"),
                PresetExercise("overhead_press", 8, 5, 5, 120, ExerciseScheme.W531_AMRAP_FSL, "5/3/1 + 5x5 FSL"),
                PresetExercise("hanging_leg_raise", 4, 10, 15, 75, ExerciseScheme.ASSISTANCE, "Core assistance"),
            )),
            PresetDay("d3", "5/3/1 Beginners · Day 3", "Bench 5/3/1 + 5x5 FSL, Squat 5/3/1 + 5x5 FSL, assistance.", listOf(
                PresetExercise("barbell_bench_press", 8, 5, 5, 120, ExerciseScheme.W531_AMRAP_FSL, "5/3/1 + 5x5 FSL"),
                PresetExercise("barbell_back_squat", 8, 5, 5, 150, ExerciseScheme.W531_AMRAP_FSL, "5/3/1 + 5x5 FSL"),
                PresetExercise("chin_up", 4, 8, 12, 75, ExerciseScheme.ASSISTANCE, "Assistance pull"),
            )),
        )

        PresetProgram.FIVE_THREE_ONE_FSL_5S_PRO -> listOf(
            PresetDay("ohp", "5/3/1 5s PRO + FSL · OHP", "5 reps on all 3 main sets + 5x5 FSL @ Week's 1st set %.", listOf(
                PresetExercise("overhead_press", 8, 5, 5, 120, ExerciseScheme.W531_5S_PRO_FSL, "5s PRO + 5x5 FSL"),
                PresetExercise("chin_up", 4, 8, 12, 90, ExerciseScheme.ASSISTANCE, "25-50 reps pull"),
                PresetExercise("chest_dip", 4, 10, 15, 90, ExerciseScheme.ASSISTANCE, "25-50 reps push"),
            )),
            PresetDay("dl", "5/3/1 5s PRO + FSL · Deadlift", "5 reps on all 3 main sets + 5x5 FSL @ Week's 1st set %.", listOf(
                PresetExercise("conventional_deadlift", 8, 5, 5, 150, ExerciseScheme.W531_5S_PRO_FSL, "5s PRO + 5x5 FSL"),
                PresetExercise("barbell_row", 4, 8, 12, 90, ExerciseScheme.ASSISTANCE, "25-50 reps pull"),
                PresetExercise("hanging_leg_raise", 4, 10, 15, 75, ExerciseScheme.ASSISTANCE, "25-50 reps core"),
            )),
            PresetDay("bench", "5/3/1 5s PRO + FSL · Bench", "5 reps on all 3 main sets + 5x5 FSL @ Week's 1st set %.", listOf(
                PresetExercise("barbell_bench_press", 8, 5, 5, 120, ExerciseScheme.W531_5S_PRO_FSL, "5s PRO + 5x5 FSL"),
                PresetExercise("dumbbell_row", 4, 10, 12, 90, ExerciseScheme.ASSISTANCE, "25-50 reps pull"),
                PresetExercise("triceps_pushdown", 4, 12, 15, 75, ExerciseScheme.ASSISTANCE, "25-50 reps push"),
            )),
            PresetDay("squat", "5/3/1 5s PRO + FSL · Squat", "5 reps on all 3 main sets + 5x5 FSL @ Week's 1st set %.", listOf(
                PresetExercise("barbell_back_squat", 8, 5, 5, 150, ExerciseScheme.W531_5S_PRO_FSL, "5s PRO + 5x5 FSL"),
                PresetExercise("lat_pulldown", 4, 10, 12, 90, ExerciseScheme.ASSISTANCE, "25-50 reps pull"),
                PresetExercise("hanging_leg_raise", 4, 10, 15, 75, ExerciseScheme.ASSISTANCE, "25-50 reps core"),
            )),
        )

        PresetProgram.FIVE_THREE_ONE_1000_AWESOME -> listOf(
            PresetDay("d1", "5/3/1 1000% Awesome · Day 1", "Squat 5s PRO + Bench 5x5 @ 85% TM + assistance.", listOf(
                PresetExercise("barbell_back_squat", 3, 5, 5, 180, ExerciseScheme.W531_5S_PRO, "5s PRO main lift"),
                PresetExercise("barbell_bench_press", 5, 5, 5, 120, ExerciseScheme.W531_OPPOSE_5X5, "5x5 @ 85% TM"),
                PresetExercise("chin_up", 4, 8, 12, 90, ExerciseScheme.ASSISTANCE, "25-50 reps pull"),
            )),
            PresetDay("d2", "5/3/1 1000% Awesome · Day 2", "Deadlift 5s PRO + OHP 5x5 @ 85% TM + assistance.", listOf(
                PresetExercise("conventional_deadlift", 3, 5, 5, 210, ExerciseScheme.W531_5S_PRO, "5s PRO main lift"),
                PresetExercise("overhead_press", 5, 5, 5, 120, ExerciseScheme.W531_OPPOSE_5X5, "5x5 @ 85% TM"),
                PresetExercise("barbell_curl", 4, 10, 12, 75, ExerciseScheme.ASSISTANCE, "25-50 reps curl"),
            )),
            PresetDay("d3", "5/3/1 1000% Awesome · Day 3", "Bench 5s PRO + Squat 5x5 @ 85% TM + assistance.", listOf(
                PresetExercise("barbell_bench_press", 3, 5, 5, 180, ExerciseScheme.W531_5S_PRO, "5s PRO main lift"),
                PresetExercise("barbell_back_squat", 5, 5, 5, 150, ExerciseScheme.W531_OPPOSE_5X5, "5x5 @ 85% TM"),
                PresetExercise("dumbbell_row", 4, 10, 12, 90, ExerciseScheme.ASSISTANCE, "25-50 reps pull"),
            )),
        )
    }

    /**
     * Dynamically generates set seeds for an exercise inside a preset program routine, computing
     * working weights and reps from Training Maxes or logged session history.
     */
    fun generateSets(
        scheme: ExerciseScheme,
        exerciseId: String,
        targetSets: Int,
        repsMin: Int,
        settings: AppSettings,
        exerciseHistory: List<LoggedLiftSession>,
        previousFallback: List<LoggedSetSnapshot>,
    ): List<SetSeed>? {
        val unit = settings.unit
        val barDisplay = settings.barWeight.takeIf { it > 0.0 } ?: Defaults.bar(unit)
        val plates = settings.plates.ifEmpty { Defaults.plates(unit) }
        fun roundBar(kg: Double): Double = roundToBarStepKg(kg, unit, barDisplay, plates)

        val week = settings.fiveThreeOneWeek.coerceIn(1, 4)
        val tmKg = resolveTrainingMaxKg(exerciseId, settings, exerciseHistory)

        return when (scheme) {
            ExerciseScheme.W531_AMRAP -> build531Sets(tmKg, week, amrap = true, fsl = false, bbb = false, ::roundBar)
            ExerciseScheme.W531_5S_PRO -> build531Sets(tmKg, week, amrap = false, fsl = false, bbb = false, ::roundBar, force5s = true)
            ExerciseScheme.W531_5S_PRO_FSL -> build531Sets(tmKg, week, amrap = false, fsl = true, bbb = false, ::roundBar, force5s = true)
            ExerciseScheme.W531_AMRAP_FSL -> build531Sets(tmKg, week, amrap = true, fsl = true, bbb = false, ::roundBar)
            ExerciseScheme.W531_BBB -> build531Sets(tmKg, week, amrap = false, fsl = false, bbb = true, ::roundBar)
            ExerciseScheme.W531_OPPOSE_5X5 -> build531Oppose5x5(tmKg, week, ::roundBar)

            ExerciseScheme.TM_FRI_INTENSITY -> {
                val baseFri = lastTexasFridayWeightKg(exerciseHistory)
                val target = if (baseFri > 0.0) roundBar(baseFri + smallIncrementKg(exerciseId, unit)) else 0.0
                if (target > 0.0) {
                    listOf(
                        SetSeed(SetType.WARMUP, roundBar(target * 0.50), 5),
                        SetSeed(SetType.WARMUP, roundBar(target * 0.70), 3),
                        SetSeed(SetType.WARMUP, roundBar(target * 0.85), 2),
                        SetSeed(SetType.NORMAL, target, 5),
                    )
                } else {
                    listOf(SetSeed(SetType.NORMAL, 0.0, 5))
                }
            }

            ExerciseScheme.TM_MON_VOLUME -> {
                val baseFri = lastTexasFridayWeightKg(exerciseHistory)
                val target = if (baseFri > 0.0) roundBar(baseFri * 0.90) else 0.0
                val working = List(5) { SetSeed(SetType.NORMAL, target, 5) }
                if (target > 0.0) {
                    listOf(
                        SetSeed(SetType.WARMUP, roundBar(target * 0.50), 5),
                        SetSeed(SetType.WARMUP, roundBar(target * 0.75), 3),
                    ) + working
                } else working
            }

            ExerciseScheme.TM_WED_RECOVERY_SQUAT -> {
                val monWeight = lastWeightForRoutine(exerciseHistory, routineId(PresetProgram.TEXAS_METHOD, "mon"))
                val target = when {
                    monWeight > 0.0 -> roundBar(monWeight * 0.80)
                    else -> {
                        val fri = lastTexasFridayWeightKg(exerciseHistory)
                        if (fri > 0.0) roundBar(fri * 0.72) else 0.0
                    }
                }
                val working = List(2) { SetSeed(SetType.NORMAL, target, 5) }
                if (target > 0.0) listOf(SetSeed(SetType.WARMUP, roundBar(target * 0.55), 5)) + working else working
            }

            ExerciseScheme.TM_WED_RECOVERY_PRESS ->
                linearProgressionSets(exerciseId, targetSets = 3, targetReps = 5, amrap = false, unit, ::roundBar, exerciseHistory)

            ExerciseScheme.LP_3X5 ->
                linearProgressionSets(exerciseId, targetSets = targetSets, targetReps = 5, amrap = false, unit, ::roundBar, exerciseHistory)

            ExerciseScheme.GZCL_T1 ->
                gzclTierSets(exerciseId, sets = 5, targetReps = 3, amrap = true, minPrevRepsFilter = { it <= 6 }, unit, ::roundBar, exerciseHistory)

            ExerciseScheme.GZCL_T2 ->
                gzclTierSets(exerciseId, sets = 3, targetReps = 10, amrap = false, minPrevRepsFilter = { it >= 8 }, unit, ::roundBar, exerciseHistory)

            ExerciseScheme.GZCL_T3 -> {
                val prev = previousFallback.filter { it.type != SetType.WARMUP && it.weightKg > 0.0 }
                val lastWeight = prev.maxOfOrNull { it.weightKg } ?: 0.0
                val lastAmrapReps = prev.lastOrNull()?.reps ?: 0
                val nextWeight = when {
                    lastWeight <= 0.0 -> 0.0
                    lastAmrapReps >= 25 -> roundDisplayIncrementKg(lastWeight, smallIncrementKg(exerciseId, unit))
                    else -> lastWeight
                }
                List(targetSets) { i ->
                    SetSeed(if (i == targetSets - 1) SetType.FAILURE else SetType.NORMAL, nextWeight, repsMin.coerceAtLeast(15))
                }
            }

            ExerciseScheme.ASSISTANCE -> null // let SetStructure.forRoutine use normal previous-fill logic
        }
    }

    /**
     * Estimates a 90% Training Max in kg from the user's completed set history across the given sessions.
     */
    fun estimateTrainingMaxKg(sessions: List<LoggedLiftSession>, formula: OneRmFormula): Double? {
        val best1Rm = sessions.asSequence()
            .flatMap { it.sets.asSequence() }
            .filter { it.completed && it.type != SetType.WARMUP && it.weightKg > 0.0 && it.reps in 1..OneRepMax.MAX_RELIABLE_REPS }
            .mapNotNull { OneRepMax.estimate(it.weightKg, it.reps, formula) }
            .maxOrNull() ?: return null
        return best1Rm * 0.90
    }

    fun resolveTrainingMaxKg(
        exerciseId: String,
        settings: AppSettings,
        exerciseHistory: List<LoggedLiftSession>,
    ): Double {
        settings.trainingMaxKg[exerciseId]?.takeIf { it > 0.0 }?.let { return it }
        return estimateTrainingMaxKg(exerciseHistory, settings.oneRmFormula) ?: 0.0
    }

    fun roundToBarStepKg(
        targetKg: Double,
        unit: WeightUnit,
        barDisplay: Double,
        plates: PlateInventory,
    ): Double {
        if (targetKg <= 0.0) return 0.0
        val stepDisplay = plates.filterValues { it >= 2 }.keys.minOrNull()?.let { it * 2.0 }
            ?: if (unit == WeightUnit.LB) 5.0 else 2.5
        val targetDisplay = unit.fromKg(targetKg)
        val roundedDisplay = ((targetDisplay / stepDisplay).roundToInt() * stepDisplay).coerceAtLeast(barDisplay)
        return unit.toKg(roundedDisplay)
    }

    fun smallIncrementKg(exerciseId: String, unit: WeightUnit): Double {
        val isDeadlift = exerciseId == "conventional_deadlift" || exerciseId == "romanian_deadlift"
        return when (unit) {
            WeightUnit.LB -> if (isDeadlift) WeightUnit.LB.toKg(10.0) else WeightUnit.LB.toKg(5.0)
            WeightUnit.KG -> if (isDeadlift) 5.0 else 2.5
        }
    }

    private fun roundDisplayIncrementKg(currentKg: Double, incKg: Double): Double = currentKg + incKg

    private fun build531Sets(
        tmKg: Double,
        week: Int,
        amrap: Boolean,
        fsl: Boolean,
        bbb: Boolean,
        roundBar: (Double) -> Double,
        force5s: Boolean = false,
    ): List<SetSeed> {
        val (pcts, rawReps) = when (week) {
            1 -> Triple(0.65, 0.75, 0.85) to Triple(5, 5, 5)
            2 -> Triple(0.70, 0.80, 0.90) to if (force5s) Triple(5, 5, 5) else Triple(3, 3, 3)
            3 -> Triple(0.75, 0.85, 0.95) to if (force5s) Triple(5, 5, 5) else Triple(5, 3, 1)
            else -> Triple(0.40, 0.50, 0.60) to Triple(5, 5, 5)
        }
        val isDeload = week == 4
        val pctList = listOf(pcts.first, pcts.second, pcts.third)
        val repList = listOf(rawReps.first, rawReps.second, rawReps.third)
        val out = ArrayList<SetSeed>()
        fun w(pct: Double) = if (tmKg > 0.0) roundBar(tmKg * pct) else 0.0

        if (!isDeload) {
            out += SetSeed(SetType.WARMUP, w(0.40), 5)
            out += SetSeed(SetType.WARMUP, w(0.50), 5)
            out += SetSeed(SetType.WARMUP, w(0.60), 3)
        }
        pctList.forEachIndexed { idx, pct ->
            val type = if (amrap && !isDeload && idx == 2) SetType.FAILURE else SetType.NORMAL
            out += SetSeed(type, w(pct), repList[idx])
        }
        if (!isDeload && fsl) {
            val fslWeight = w(pctList.first())
            repeat(5) { out += SetSeed(SetType.NORMAL, fslWeight, 5) }
        }
        if (!isDeload && bbb) {
            val bbbWeight = w(0.50)
            repeat(5) { out += SetSeed(SetType.NORMAL, bbbWeight, 10) }
        }
        return out
    }

    private fun build531Oppose5x5(
        tmKg: Double,
        week: Int,
        roundBar: (Double) -> Double,
    ): List<SetSeed> {
        fun w(pct: Double) = if (tmKg > 0.0) roundBar(tmKg * pct) else 0.0
        if (week == 4) return List(3) { SetSeed(SetType.NORMAL, w(0.60), 5) }
        val pct = 0.85
        val target = w(pct)
        return buildList {
            add(SetSeed(SetType.WARMUP, w(0.50), 5))
            add(SetSeed(SetType.WARMUP, w(0.70), 3))
            repeat(5) { add(SetSeed(SetType.NORMAL, target, 5)) }
        }
    }

    private fun lastTexasFridayWeightKg(history: List<LoggedLiftSession>): Double {
        val friId = routineId(PresetProgram.TEXAS_METHOD, "fri")
        val ordered = history.sortedByDescending { it.startedAt }
        val friSession = ordered.firstOrNull { it.routineId == friId }
        val friWeight = friSession?.sets
            ?.filter { it.completed && it.type != SetType.WARMUP && it.weightKg > 0.0 }
            ?.maxOfOrNull { it.weightKg }
        if (friWeight != null && friWeight > 0.0) return friWeight

        // Fall back to the most recent heavy (1–6 rep) working set if no Friday workout is logged yet.
        return ordered.asSequence()
            .flatMap { it.sets.asSequence() }
            .filter { it.completed && it.type != SetType.WARMUP && it.weightKg > 0.0 && it.reps in 1..6 }
            .map { it.weightKg }
            .firstOrNull() ?: 0.0
    }

    private fun lastWeightForRoutine(history: List<LoggedLiftSession>, targetRoutineId: String): Double =
        history.asSequence()
            .filter { it.routineId == targetRoutineId }
            .sortedByDescending { it.startedAt }
            .mapNotNull { s ->
                s.sets.filter { it.completed && it.type != SetType.WARMUP && it.weightKg > 0.0 }
                    .maxOfOrNull { it.weightKg }
            }
            .firstOrNull() ?: 0.0

    private fun linearProgressionSets(
        exerciseId: String,
        targetSets: Int,
        targetReps: Int,
        amrap: Boolean,
        unit: WeightUnit,
        roundBar: (Double) -> Double,
        history: List<LoggedLiftSession>,
    ): List<SetSeed> {
        val last = history.sortedByDescending { it.startedAt }
            .firstOrNull { s -> s.sets.any { it.completed && it.type != SetType.WARMUP && it.weightKg > 0.0 } }
        val workingPrev = last?.sets?.filter { it.completed && it.type != SetType.WARMUP && it.weightKg > 0.0 }.orEmpty()
        val prevWeight = workingPrev.maxOfOrNull { it.weightKg } ?: 0.0
        val succeeded = workingPrev.size >= targetSets && workingPrev.all { it.reps >= targetReps }
        val nextWeight = when {
            prevWeight <= 0.0 -> 0.0
            succeeded -> roundBar(prevWeight + smallIncrementKg(exerciseId, unit))
            else -> prevWeight
        }
        val warmups = if (nextWeight > 0.0) {
            listOf(
                SetSeed(SetType.WARMUP, roundBar(nextWeight * 0.50), 5),
                SetSeed(SetType.WARMUP, roundBar(nextWeight * 0.75), 3),
            )
        } else emptyList()
        val working = List(targetSets) { i ->
            SetSeed(if (amrap && i == targetSets - 1) SetType.FAILURE else SetType.NORMAL, nextWeight, targetReps)
        }
        return warmups + working
    }

    private fun gzclTierSets(
        exerciseId: String,
        sets: Int,
        targetReps: Int,
        amrap: Boolean,
        minPrevRepsFilter: (Int) -> Boolean,
        unit: WeightUnit,
        roundBar: (Double) -> Double,
        history: List<LoggedLiftSession>,
    ): List<SetSeed> {
        val matching = history.sortedByDescending { it.startedAt }
            .firstOrNull { s ->
                s.sets.any { it.completed && it.type != SetType.WARMUP && it.weightKg > 0.0 && minPrevRepsFilter(it.reps) }
            }
        val workingPrev = matching?.sets?.filter { it.completed && it.type != SetType.WARMUP && it.weightKg > 0.0 }.orEmpty()
        val prevWeight = workingPrev.maxOfOrNull { it.weightKg } ?: 0.0
        val succeeded = workingPrev.size >= sets && workingPrev.all { it.reps >= targetReps }
        val nextWeight = when {
            prevWeight <= 0.0 -> 0.0
            succeeded -> roundBar(prevWeight + gzclIncrementKg(exerciseId, unit))
            else -> prevWeight
        }
        val warmups = if (nextWeight > 0.0) {
            listOf(SetSeed(SetType.WARMUP, roundBar(nextWeight * 0.60), 5))
        } else emptyList()
        val working = List(sets) { i ->
            SetSeed(if (amrap && i == sets - 1) SetType.FAILURE else SetType.NORMAL, nextWeight, targetReps)
        }
        return warmups + working
    }

    private fun gzclIncrementKg(exerciseId: String, unit: WeightUnit): Double {
        val isLower = exerciseId == "barbell_back_squat" || exerciseId == "conventional_deadlift"
        return when (unit) {
            WeightUnit.LB -> if (isLower) WeightUnit.LB.toKg(10.0) else WeightUnit.LB.toKg(5.0)
            WeightUnit.KG -> if (isLower) 5.0 else 2.5
        }
    }
}
