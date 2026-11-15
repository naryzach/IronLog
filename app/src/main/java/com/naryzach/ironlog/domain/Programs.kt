package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.data.settings.Defaults
import com.naryzach.ironlog.data.settings.PlateInventory
import com.naryzach.ironlog.data.settings.ProgramStartMode
import kotlin.math.abs
import kotlin.math.roundToInt

enum class PresetProgram(
    val id: String,
    val label: String,
    val group: String,
    val summary: String,
    val usesTrainingMax: Boolean = false,
    val usesFiveThreeOneCycle: Boolean = false,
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
        summary = "4-day T1 (5x3+ → 6x2+ → 10x1+), T2 (3x10 → 3x8 → 3x6), T3 (3x15+) auto-staging",
    ),
    STRONGLIFTS_5X5(
        id = "stronglifts_5x5",
        label = "StrongLifts 5x5",
        group = "Linear progression",
        summary = "3x/week A/B 5x5 linear progression (+5/10 lb per session, 10% deload on 3 stalls)",
    ),
    GREYSKULL_LP(
        id = "greyskull_lp",
        label = "Greyskull LP (Phrak's)",
        group = "Linear progression",
        summary = "3x/week 2x5, 1x5+ AMRAP (10% deload immediately if <5 reps on last set)",
    ),
    TEXAS_METHOD(
        id = "texas_method",
        label = "Texas Method",
        group = "Weekly progression",
        summary = "Mon 5x5 @ 90% Fri · Wed recovery · Fri 1x5 @ +5 lb over last Friday",
    ),
    MADCOW_5X5(
        id = "madcow_5x5",
        label = "Madcow 5x5",
        group = "Weekly progression",
        summary = "Mon ramped 5x5 · Wed light 4x5 · Fri 4x5 + heavy 1x3 PR + 1x8 backoff",
    ),
    FIVE_THREE_ONE_CLASSIC(
        id = "531_classic",
        label = "Classic (AMRAPs)",
        group = "5/3/1",
        summary = "4-day main sets (65/75/85 → 70/80/90 → 75/85/95% TM) with PR AMRAPs",
        usesTrainingMax = true,
        usesFiveThreeOneCycle = true,
    ),
    FIVE_THREE_ONE_BBB(
        id = "531_bbb",
        label = "Boring But Big (BBB)",
        group = "5/3/1",
        summary = "Main sets + 5x10 supplemental @ 50% TM for hypertrophy",
        usesTrainingMax = true,
        usesFiveThreeOneCycle = true,
    ),
    FIVE_THREE_ONE_BEGINNERS(
        id = "531_beginners",
        label = "For Beginners",
        group = "5/3/1",
        summary = "3x/week two-lift days (Squat+Bench Mon/Fri, Deadlift+OHP Wed) + 5x5 FSL",
        usesTrainingMax = true,
        usesFiveThreeOneCycle = true,
    ),
    FIVE_THREE_ONE_FSL_5S_PRO(
        id = "531_5spro_fsl",
        label = "5s PRO + FSL",
        group = "5/3/1",
        summary = "5 reps across all main sets + 5x5 First Set Last (65/70/75% TM)",
        usesTrainingMax = true,
        usesFiveThreeOneCycle = true,
    ),
    FIVE_THREE_ONE_1000_AWESOME(
        id = "531_1000_awesome",
        label = "1000% Awesome",
        group = "5/3/1",
        summary = "3x/week full-body: 5s PRO main lift + opposing 5x5 @ 85% TM",
        usesTrainingMax = true,
        usesFiveThreeOneCycle = true,
    ),
    NSUNS_531_LP(
        id = "nsuns_531_4day",
        label = "nSuns LP (4-Day)",
        group = "5/3/1",
        summary = "9-set %TM pyramid (heavy 1+ AMRAP) + 8-set T2 opposing compound lift",
        usesTrainingMax = true,
    ),
    DOUBLE_PROGRESSION_UL(
        id = "double_prog_ul",
        label = "Double Progression (Upper/Lower)",
        group = "Hypertrophy progression",
        summary = "4-day Upper/Lower: hit top reps across sets to earn weight increase",
    ),
    ;

    val fullLabel: String
        get() = if (group == "5/3/1") "5/3/1 · $label" else label
}

enum class ExerciseScheme {
    LP_3X5,
    LP_5X5,
    GSLP_AMRAP,
    GZCL_T1,
    GZCL_T2,
    GZCL_T3,
    TM_MON_VOLUME,
    TM_WED_RECOVERY_SQUAT,
    TM_WED_RECOVERY_PRESS,
    TM_FRI_INTENSITY,
    MADCOW_MON,
    MADCOW_WED,
    MADCOW_FRI,
    W531_AMRAP,
    W531_5S_PRO_FSL,
    W531_AMRAP_FSL,
    W531_BBB,
    W531_5S_PRO,
    W531_OPPOSE_5X5,
    NSUNS_T1,
    NSUNS_T2,
    DOUBLE_PROGRESSION,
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
                notes = "T1: 5x3+ → 6x2+ → 10x1+ → reset 85%. T2: 3x10 → 3x8 → 3x6 → reset. T3: 3x15+ (25+ last set).",
                exercises = listOf(
                    PresetExercise("barbell_back_squat", 5, 3, 3, 180, ExerciseScheme.GZCL_T1, "T1 5x3+ → 6x2+ → 10x1+ (auto-stages)"),
                    PresetExercise("barbell_bench_press", 3, 10, 10, 120, ExerciseScheme.GZCL_T2, "T2 3x10 → 3x8 → 3x6 (auto-stages)"),
                    PresetExercise("lat_pulldown", 3, 15, 15, 90, ExerciseScheme.GZCL_T3, "T3 3x15+ (AMRAP last set)"),
                ),
            ),
            PresetDay(
                id = "b1",
                name = "GZCLP · Day B1",
                notes = "T1: 5x3+ → 6x2+ → 10x1+ → reset 85%. T2: 3x10 → 3x8 → 3x6 → reset. T3: 3x15+ (25+ last set).",
                exercises = listOf(
                    PresetExercise("overhead_press", 5, 3, 3, 180, ExerciseScheme.GZCL_T1, "T1 5x3+ → 6x2+ → 10x1+ (auto-stages)"),
                    PresetExercise("conventional_deadlift", 3, 10, 10, 150, ExerciseScheme.GZCL_T2, "T2 3x10 → 3x8 → 3x6 (auto-stages)"),
                    PresetExercise("dumbbell_row", 3, 15, 15, 90, ExerciseScheme.GZCL_T3, "T3 3x15+ (AMRAP last set)"),
                ),
            ),
            PresetDay(
                id = "a2",
                name = "GZCLP · Day A2",
                notes = "T1: 5x3+ → 6x2+ → 10x1+ → reset 85%. T2: 3x10 → 3x8 → 3x6 → reset. T3: 3x15+ (25+ last set).",
                exercises = listOf(
                    PresetExercise("barbell_bench_press", 5, 3, 3, 180, ExerciseScheme.GZCL_T1, "T1 5x3+ → 6x2+ → 10x1+ (auto-stages)"),
                    PresetExercise("barbell_back_squat", 3, 10, 10, 150, ExerciseScheme.GZCL_T2, "T2 3x10 → 3x8 → 3x6 (auto-stages)"),
                    PresetExercise("lat_pulldown", 3, 15, 15, 90, ExerciseScheme.GZCL_T3, "T3 3x15+ (AMRAP last set)"),
                ),
            ),
            PresetDay(
                id = "b2",
                name = "GZCLP · Day B2",
                notes = "T1: 5x3+ → 6x2+ → 10x1+ → reset 85%. T2: 3x10 → 3x8 → 3x6 → reset. T3: 3x15+ (25+ last set).",
                exercises = listOf(
                    PresetExercise("conventional_deadlift", 5, 3, 3, 210, ExerciseScheme.GZCL_T1, "T1 5x3+ → 6x2+ → 10x1+ (auto-stages)"),
                    PresetExercise("overhead_press", 3, 10, 10, 120, ExerciseScheme.GZCL_T2, "T2 3x10 → 3x8 → 3x6 (auto-stages)"),
                    PresetExercise("dumbbell_row", 3, 15, 15, 90, ExerciseScheme.GZCL_T3, "T3 3x15+ (AMRAP last set)"),
                ),
            ),
        )

        PresetProgram.STRONGLIFTS_5X5 -> listOf(
            PresetDay(
                id = "a",
                name = "StrongLifts 5x5 · Workout A",
                notes = "Alternate A and B 3x/week. Add 5 lb on 5x5 completion; 10% deload after 3 consecutive misses.",
                exercises = listOf(
                    PresetExercise("barbell_back_squat", 5, 5, 5, 180, ExerciseScheme.LP_5X5, "5x5 linear progression"),
                    PresetExercise("barbell_bench_press", 5, 5, 5, 180, ExerciseScheme.LP_5X5, "5x5 linear progression"),
                    PresetExercise("barbell_row", 5, 5, 5, 150, ExerciseScheme.LP_5X5, "5x5 Pendlay / barbell row"),
                ),
            ),
            PresetDay(
                id = "b",
                name = "StrongLifts 5x5 · Workout B",
                notes = "Alternate A and B 3x/week. Add 5 lb (10 lb Deadlift) on completion; 10% deload after 3 misses.",
                exercises = listOf(
                    PresetExercise("barbell_back_squat", 5, 5, 5, 180, ExerciseScheme.LP_5X5, "5x5 linear progression"),
                    PresetExercise("overhead_press", 5, 5, 5, 180, ExerciseScheme.LP_5X5, "5x5 linear progression"),
                    PresetExercise("conventional_deadlift", 1, 5, 5, 240, ExerciseScheme.LP_5X5, "1x5 heavy working set"),
                ),
            ),
        )

        PresetProgram.GREYSKULL_LP -> listOf(
            PresetDay(
                id = "a",
                name = "Greyskull LP · Day A",
                notes = "Alternate A and B 3x/week. 2x5 + 1x5+ AMRAP. Deload 10% immediately if last set < 5 reps.",
                exercises = listOf(
                    PresetExercise("overhead_press", 3, 5, 5, 180, ExerciseScheme.GSLP_AMRAP, "2x5, 1x5+ (double jump on 10+ reps)"),
                    PresetExercise("chin_up", 3, 5, 8, 120, ExerciseScheme.ASSISTANCE, "2x5, 1x5+ bodyweight / weighted"),
                    PresetExercise("barbell_back_squat", 3, 5, 5, 180, ExerciseScheme.GSLP_AMRAP, "2x5, 1x5+ (double jump on 10+ reps)"),
                ),
            ),
            PresetDay(
                id = "b",
                name = "Greyskull LP · Day B",
                notes = "Alternate A and B 3x/week. 2x5 + 1x5+ AMRAP (1x5+ Deadlift). Deload 10% if < 5 reps.",
                exercises = listOf(
                    PresetExercise("barbell_bench_press", 3, 5, 5, 180, ExerciseScheme.GSLP_AMRAP, "2x5, 1x5+ (double jump on 10+ reps)"),
                    PresetExercise("barbell_row", 3, 5, 5, 150, ExerciseScheme.GSLP_AMRAP, "2x5, 1x5+ (double jump on 10+ reps)"),
                    PresetExercise("conventional_deadlift", 1, 5, 5, 240, ExerciseScheme.GSLP_AMRAP, "1x5+ AMRAP"),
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

        PresetProgram.MADCOW_5X5 -> listOf(
            PresetDay(
                id = "mon",
                name = "Madcow 5x5 · Mon (Volume)",
                notes = "Ramped 5x5 (50 → 62.5 → 75 → 87.5 → 100% of Friday's new 5RM target).",
                exercises = listOf(
                    PresetExercise("barbell_back_squat", 5, 5, 5, 180, ExerciseScheme.MADCOW_MON, "5 ramped sets to top 5"),
                    PresetExercise("barbell_bench_press", 5, 5, 5, 180, ExerciseScheme.MADCOW_MON, "5 ramped sets to top 5"),
                    PresetExercise("barbell_row", 5, 5, 5, 150, ExerciseScheme.MADCOW_MON, "5 ramped sets to top 5"),
                ),
            ),
            PresetDay(
                id = "wed",
                name = "Madcow 5x5 · Wed (Light)",
                notes = "Recovery day: 4x5 ramped Squat (repeats Mon's first 3 sets twice at 75%), OHP 4x5, Deadlift 4x5.",
                exercises = listOf(
                    PresetExercise("barbell_back_squat", 4, 5, 5, 150, ExerciseScheme.MADCOW_WED, "4x5 light/recovery ramped"),
                    PresetExercise("overhead_press", 4, 5, 5, 150, ExerciseScheme.MADCOW_WED, "4x5 ramped press"),
                    PresetExercise("conventional_deadlift", 4, 5, 5, 210, ExerciseScheme.MADCOW_WED, "4x5 ramped deadlift"),
                ),
            ),
            PresetDay(
                id = "fri",
                name = "Madcow 5x5 · Fri (PR Triple)",
                notes = "4 ramped sets of 5 + heavy PR triple (102.5% Mon) + 1x8 backoff @ 75%.",
                exercises = listOf(
                    PresetExercise("barbell_back_squat", 6, 3, 8, 210, ExerciseScheme.MADCOW_FRI, "4x5 + 1x3 PR + 1x8 backoff"),
                    PresetExercise("barbell_bench_press", 6, 3, 8, 180, ExerciseScheme.MADCOW_FRI, "4x5 + 1x3 PR + 1x8 backoff"),
                    PresetExercise("barbell_row", 6, 3, 8, 150, ExerciseScheme.MADCOW_FRI, "4x5 + 1x3 PR + 1x8 backoff"),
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

        PresetProgram.NSUNS_531_LP -> listOf(
            PresetDay("d1", "nSuns 5/3/1 · Day 1 (Bench Vol + OHP)", "High-volume Bench pyramid + 8-set OHP T2 + back/arms.", listOf(
                PresetExercise("barbell_bench_press", 9, 3, 8, 150, ExerciseScheme.NSUNS_T1, "9-set %TM pyramid (1+ AMRAP @ 95% if heavy day)"),
                PresetExercise("overhead_press", 8, 3, 8, 120, ExerciseScheme.NSUNS_T2, "8-set T2 (50/60/70% TM)"),
                PresetExercise("dumbbell_row", 4, 10, 12, 90, ExerciseScheme.ASSISTANCE, "Back assistance"),
            )),
            PresetDay("d2", "nSuns 5/3/1 · Day 2 (Squat + RDL)", "Squat 9-set 1+ pyramid + 8-set Romanian Deadlift + abs.", listOf(
                PresetExercise("barbell_back_squat", 9, 1, 5, 180, ExerciseScheme.NSUNS_T1, "9-set %TM pyramid (1+ AMRAP @ 95%)"),
                PresetExercise("romanian_deadlift", 8, 3, 8, 120, ExerciseScheme.NSUNS_T2, "8-set T2 @ %TM"),
                PresetExercise("hanging_leg_raise", 4, 10, 15, 75, ExerciseScheme.ASSISTANCE, "Abs"),
            )),
            PresetDay("d3", "nSuns 5/3/1 · Day 3 (OHP + Close Grip)", "OHP 9-set 1+ pyramid + 8-set Close-Grip Bench + pull.", listOf(
                PresetExercise("overhead_press", 9, 1, 5, 150, ExerciseScheme.NSUNS_T1, "9-set %TM pyramid (1+ AMRAP @ 95%)"),
                PresetExercise("close_grip_bench_press", 8, 3, 8, 120, ExerciseScheme.NSUNS_T2, "8-set T2 @ % Bench TM"),
                PresetExercise("chin_up", 4, 8, 12, 90, ExerciseScheme.ASSISTANCE, "Pull assistance"),
            )),
            PresetDay("d4", "nSuns 5/3/1 · Day 4 (Deadlift + Front Squat)", "Deadlift 9-set 1+ pyramid + 8-set Front Squat + back/abs.", listOf(
                PresetExercise("conventional_deadlift", 9, 1, 5, 180, ExerciseScheme.NSUNS_T1, "9-set %TM pyramid (1+ AMRAP @ 95%)"),
                PresetExercise("front_squat", 8, 3, 8, 120, ExerciseScheme.NSUNS_T2, "8-set T2 @ % Squat TM"),
                PresetExercise("barbell_row", 4, 8, 12, 90, ExerciseScheme.ASSISTANCE, "Back assistance"),
            )),
        )

        PresetProgram.DOUBLE_PROGRESSION_UL -> listOf(
            PresetDay("upper_a", "Double Prog · Upper A", "Hit top reps across all working sets to add weight next time.", listOf(
                PresetExercise("barbell_bench_press", 3, 6, 10, 150, ExerciseScheme.DOUBLE_PROGRESSION, "3x6-10 double progression"),
                PresetExercise("barbell_row", 3, 8, 12, 120, ExerciseScheme.DOUBLE_PROGRESSION, "3x8-12 double progression"),
                PresetExercise("overhead_press", 3, 8, 12, 120, ExerciseScheme.DOUBLE_PROGRESSION, "3x8-12 double progression"),
                PresetExercise("lat_pulldown", 3, 10, 15, 90, ExerciseScheme.DOUBLE_PROGRESSION, "3x10-15 double progression"),
                PresetExercise("lateral_raise", 3, 12, 15, 75, ExerciseScheme.DOUBLE_PROGRESSION, "3x12-15 double progression"),
            )),
            PresetDay("lower_a", "Double Prog · Lower A", "Hit top reps across all working sets to add weight next time.", listOf(
                PresetExercise("barbell_back_squat", 3, 6, 10, 180, ExerciseScheme.DOUBLE_PROGRESSION, "3x6-10 double progression"),
                PresetExercise("romanian_deadlift", 3, 8, 12, 150, ExerciseScheme.DOUBLE_PROGRESSION, "3x8-12 double progression"),
                PresetExercise("leg_press", 3, 10, 15, 120, ExerciseScheme.DOUBLE_PROGRESSION, "3x10-15 double progression"),
                PresetExercise("lying_leg_curl", 3, 10, 15, 90, ExerciseScheme.DOUBLE_PROGRESSION, "3x10-15 double progression"),
                PresetExercise("standing_calf_raise", 4, 12, 15, 75, ExerciseScheme.DOUBLE_PROGRESSION, "4x12-15 double progression"),
            )),
            PresetDay("upper_b", "Double Prog · Upper B", "Hit top reps across all working sets to add weight next time.", listOf(
                PresetExercise("incline_dumbbell_press", 3, 8, 12, 120, ExerciseScheme.DOUBLE_PROGRESSION, "3x8-12 double progression"),
                PresetExercise("seated_cable_row", 3, 8, 12, 120, ExerciseScheme.DOUBLE_PROGRESSION, "3x8-12 double progression"),
                PresetExercise("seated_overhead_press_dumbbell", 3, 8, 12, 120, ExerciseScheme.DOUBLE_PROGRESSION, "3x8-12 double progression"),
                PresetExercise("chin_up", 3, 8, 12, 90, ExerciseScheme.DOUBLE_PROGRESSION, "3x8-12 double progression"),
                PresetExercise("dumbbell_curl", 3, 10, 15, 75, ExerciseScheme.DOUBLE_PROGRESSION, "3x10-15 double progression"),
                PresetExercise("triceps_pushdown", 3, 10, 15, 75, ExerciseScheme.DOUBLE_PROGRESSION, "3x10-15 double progression"),
            )),
            PresetDay("lower_b", "Double Prog · Lower B", "Hit top reps across all working sets to add weight next time.", listOf(
                PresetExercise("conventional_deadlift", 3, 5, 8, 180, ExerciseScheme.DOUBLE_PROGRESSION, "3x5-8 double progression"),
                PresetExercise("front_squat", 3, 6, 10, 150, ExerciseScheme.DOUBLE_PROGRESSION, "3x6-10 double progression"),
                PresetExercise("bulgarian_split_squat", 3, 8, 12, 120, ExerciseScheme.DOUBLE_PROGRESSION, "3x8-12 per leg"),
                PresetExercise("seated_leg_curl", 3, 10, 15, 90, ExerciseScheme.DOUBLE_PROGRESSION, "3x10-15 double progression"),
                PresetExercise("seated_calf_raise", 4, 12, 15, 75, ExerciseScheme.DOUBLE_PROGRESSION, "4x12-15 double progression"),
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
        repsMax: Int = repsMin,
        currentRoutineId: String? = null,
    ): List<SetSeed>? {
        val unit = settings.unit
        val barDisplay = settings.barWeight.takeIf { it > 0.0 } ?: Defaults.bar(unit)
        val plates = settings.plates.ifEmpty { Defaults.plates(unit) }
        fun roundBar(kg: Double): Double = roundToBarStepKg(kg, unit, barDisplay, plates)

        val week = settings.fiveThreeOneWeek.coerceIn(1, 4)
        val active = activeHistory(exerciseHistory, settings)
        val isFresh = settings.programStartedAt > 0L && settings.programStartMode == ProgramStartMode.FRESH_1RM
        val tmKg = resolveTrainingMaxKg(exerciseId, settings, active.ifEmpty { if (isFresh) emptyList() else exerciseHistory })

        return when (scheme) {
            ExerciseScheme.W531_AMRAP -> build531Sets(tmKg, week, amrap = true, fsl = false, bbb = false, ::roundBar)
            ExerciseScheme.W531_5S_PRO -> build531Sets(tmKg, week, amrap = false, fsl = false, bbb = false, ::roundBar, force5s = true)
            ExerciseScheme.W531_5S_PRO_FSL -> build531Sets(tmKg, week, amrap = false, fsl = true, bbb = false, ::roundBar, force5s = true)
            ExerciseScheme.W531_AMRAP_FSL -> build531Sets(tmKg, week, amrap = true, fsl = true, bbb = false, ::roundBar)
            ExerciseScheme.W531_BBB -> build531Sets(tmKg, week, amrap = false, fsl = false, bbb = true, ::roundBar)
            ExerciseScheme.W531_OPPOSE_5X5 -> build531Oppose5x5(tmKg, week, ::roundBar)
            ExerciseScheme.NSUNS_T1 -> buildNsunsT1Sets(tmKg, ::roundBar)
            ExerciseScheme.NSUNS_T2 -> {
                val mappedTmKg = resolveNsunsT2TmKg(exerciseId, settings, active.ifEmpty { if (isFresh) emptyList() else exerciseHistory })
                buildNsunsT2Sets(mappedTmKg, ::roundBar)
            }

            ExerciseScheme.TM_FRI_INTENSITY -> {
                val inc = smallIncrementKg(exerciseId, unit, settings.progressionMicroStep)
                val loggedFri = loggedTexasFridayWeightKg(active)
                val target = when {
                    loggedFri > 0.0 -> roundBar(loggedFri + inc)
                    else -> {
                        val fallbackFri = if (settings.programStartedAt == 0L) lastTexasFridayWeightKg(exerciseHistory) else 0.0
                        when {
                            fallbackFri > 0.0 -> roundBar(fallbackFri + inc)
                            else -> seedWorkingWeightKg(exerciseId, 5, settings, exerciseHistory, ::roundBar)
                        }
                    }
                }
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
                val baseFri = lastTexasFridayWeightKg(active)
                    .takeIf { it > 0.0 }
                    ?: if (settings.programStartedAt == 0L) lastTexasFridayWeightKg(exerciseHistory) else 0.0
                val seedFri = if (baseFri > 0.0) baseFri else seedWorkingWeightKg(exerciseId, 5, settings, exerciseHistory, ::roundBar)
                val volFactor = settings.texasVolumePercent.coerceIn(75, 95) / 100.0
                val target = if (seedFri > 0.0) roundBar(seedFri * volFactor) else 0.0
                val working = List(5) { SetSeed(SetType.NORMAL, target, 5) }
                if (target > 0.0) {
                    listOf(
                        SetSeed(SetType.WARMUP, roundBar(target * 0.50), 5),
                        SetSeed(SetType.WARMUP, roundBar(target * 0.75), 3),
                    ) + working
                } else working
            }

            ExerciseScheme.TM_WED_RECOVERY_SQUAT -> {
                val monWeight = lastWeightForRoutine(active, routineId(PresetProgram.TEXAS_METHOD, "mon"))
                val target = when {
                    monWeight > 0.0 -> roundBar(monWeight * 0.80)
                    else -> {
                        val fri = lastTexasFridayWeightKg(active)
                            .takeIf { it > 0.0 }
                            ?: if (settings.programStartedAt == 0L) lastTexasFridayWeightKg(exerciseHistory) else 0.0
                        val seedFri = if (fri > 0.0) fri else seedWorkingWeightKg(exerciseId, 5, settings, exerciseHistory, ::roundBar)
                        if (seedFri > 0.0) roundBar(seedFri * 0.72) else 0.0
                    }
                }
                val working = List(2) { SetSeed(SetType.NORMAL, target, 5) }
                if (target > 0.0) listOf(SetSeed(SetType.WARMUP, roundBar(target * 0.55), 5)) + working else working
            }

            ExerciseScheme.TM_WED_RECOVERY_PRESS ->
                linearProgressionSets(exerciseId, targetSets = 3, targetReps = 5, amrap = false, unit, ::roundBar, settings, exerciseHistory, currentRoutineId)

            ExerciseScheme.LP_3X5, ExerciseScheme.LP_5X5 ->
                linearProgressionSets(exerciseId, targetSets = targetSets, targetReps = 5, amrap = false, unit, ::roundBar, settings, exerciseHistory, currentRoutineId)

            ExerciseScheme.GSLP_AMRAP ->
                greyskullSets(exerciseId, targetSets = targetSets, targetReps = 5, unit, ::roundBar, settings, exerciseHistory, currentRoutineId)

            ExerciseScheme.MADCOW_MON ->
                madcowMonSets(exerciseId, unit, ::roundBar, settings, exerciseHistory)

            ExerciseScheme.MADCOW_WED ->
                madcowWedSets(exerciseId, unit, ::roundBar, settings, exerciseHistory)

            ExerciseScheme.MADCOW_FRI ->
                madcowFriSets(exerciseId, unit, ::roundBar, settings, exerciseHistory)

            ExerciseScheme.GZCL_T1 ->
                gzclStagedSets(
                    exerciseId = exerciseId,
                    stages = listOf(5 to 3, 6 to 2, 10 to 1),
                    amrap = true,
                    isT2 = false,
                    unit = unit,
                    roundBar = ::roundBar,
                    settings = settings,
                    history = exerciseHistory,
                    currentRoutineId = currentRoutineId,
                )

            ExerciseScheme.GZCL_T2 ->
                gzclStagedSets(
                    exerciseId = exerciseId,
                    stages = listOf(3 to 10, 3 to 8, 3 to 6),
                    amrap = false,
                    isT2 = true,
                    unit = unit,
                    roundBar = ::roundBar,
                    settings = settings,
                    history = exerciseHistory,
                    currentRoutineId = currentRoutineId,
                )

            ExerciseScheme.GZCL_T3 -> {
                val activeForRoutine = active.filter { currentRoutineId == null || it.routineId == currentRoutineId }
                val latestActiveWork = activeForRoutine
                    .sortedByDescending { it.startedAt }
                    .firstOrNull { completedWorkingSets(it).isNotEmpty() }
                    ?.let(::completedWorkingSets)
                val prev = when {
                    latestActiveWork != null -> latestActiveWork
                    isFresh -> emptyList()
                    else -> previousFallback.filter { it.type != SetType.WARMUP && it.weightKg > 0.0 }
                }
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

            ExerciseScheme.DOUBLE_PROGRESSION ->
                doubleProgressionSets(exerciseId, targetSets, repsMin, repsMax, unit, ::roundBar, settings, exerciseHistory, previousFallback)

            ExerciseScheme.ASSISTANCE -> null // let SetStructure.forRoutine use normal previous-fill logic
        }
    }

    /** Estimates an overall 1RM in kg from the user's completed working sets across the given sessions. */
    fun estimateOneRepMaxKg(sessions: List<LoggedLiftSession>, formula: OneRmFormula): Double? =
        sessions.asSequence()
            .flatMap { it.sets.asSequence() }
            .filter { it.completed && it.type != SetType.WARMUP && it.weightKg > 0.0 && it.reps in 1..OneRepMax.MAX_RELIABLE_REPS }
            .mapNotNull { OneRepMax.estimate(it.weightKg, it.reps, formula) }
            .maxOrNull()

    /**
     * Estimates a 90% Training Max in kg from the user's completed set history across the given sessions.
     */
    fun estimateTrainingMaxKg(sessions: List<LoggedLiftSession>, formula: OneRmFormula): Double? =
        estimateOneRepMaxKg(sessions, formula)?.times(0.90)

    fun resolveTrainingMaxKg(
        exerciseId: String,
        settings: AppSettings,
        exerciseHistory: List<LoggedLiftSession>,
    ): Double {
        settings.trainingMaxKg[exerciseId]?.takeIf { it > 0.0 }?.let { return it }
        settings.programOneRmKg[exerciseId]?.takeIf { it > 0.0 }?.let { oneRm ->
            val pct = if (settings.programStartMode == ProgramStartMode.FRESH_1RM) 0.85 else 0.90
            return oneRm * pct
        }
        return estimateTrainingMaxKg(exerciseHistory, settings.oneRmFormula) ?: 0.0
    }

    private fun activeHistory(
        history: List<LoggedLiftSession>,
        settings: AppSettings,
    ): List<LoggedLiftSession> =
        if (settings.programStartedAt > 0L) history.filter { it.startedAt >= settings.programStartedAt } else history

    private fun seedWorkingWeightKg(
        exerciseId: String,
        targetReps: Int,
        settings: AppSettings,
        fullHistory: List<LoggedLiftSession>,
        roundBar: (Double) -> Double,
    ): Double {
        val oneRmKg = when (settings.programStartMode) {
            ProgramStartMode.FRESH_1RM ->
                settings.programOneRmKg[exerciseId]?.takeIf { it > 0.0 } ?: 0.0
            ProgramStartMode.EQUIVALENT ->
                settings.programOneRmKg[exerciseId]?.takeIf { it > 0.0 }
                    ?: settings.trainingMaxKg[exerciseId]?.takeIf { it > 0.0 }?.div(0.90)
                    ?: estimateOneRepMaxKg(fullHistory, settings.oneRmFormula)
                    ?: 0.0
        }
        if (oneRmKg <= 0.0) return 0.0
        val factor = if (settings.programStartMode == ProgramStartMode.FRESH_1RM) 0.85 else 0.95
        val raw = OneRepMax.weightForReps(oneRmKg, targetReps.coerceAtLeast(1), settings.oneRmFormula) * factor
        return roundBar(raw)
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

    fun smallIncrementKg(exerciseId: String, unit: WeightUnit, micro: Boolean = false): Double {
        val isDeadlift = exerciseId == "conventional_deadlift" || exerciseId == "romanian_deadlift"
        val base = when (unit) {
            WeightUnit.LB -> if (isDeadlift) WeightUnit.LB.toKg(10.0) else WeightUnit.LB.toKg(5.0)
            WeightUnit.KG -> if (isDeadlift) 5.0 else 2.5
        }
        return if (micro) base * 0.5 else base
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

    private fun loggedTexasFridayWeightKg(history: List<LoggedLiftSession>): Double {
        val friId = routineId(PresetProgram.TEXAS_METHOD, "fri")
        val friSession = history.sortedByDescending { it.startedAt }.firstOrNull { it.routineId == friId }
        return friSession?.sets
            ?.filter { it.completed && it.type != SetType.WARMUP && it.weightKg > 0.0 }
            ?.maxOfOrNull { it.weightKg } ?: 0.0
    }

    private fun lastTexasFridayWeightKg(history: List<LoggedLiftSession>): Double {
        val loggedFri = loggedTexasFridayWeightKg(history)
        if (loggedFri > 0.0) return loggedFri

        // Fall back to the most recent heavy (1–6 rep) working set if no Friday workout is logged yet.
        return history.sortedByDescending { it.startedAt }.asSequence()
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

    private fun completedWorkingSets(s: LoggedLiftSession): List<LoggedSetSnapshot> =
        s.sets.filter { it.completed && it.type != SetType.WARMUP && it.weightKg > 0.0 }

    private fun linearProgressionSets(
        exerciseId: String,
        targetSets: Int,
        targetReps: Int,
        amrap: Boolean,
        unit: WeightUnit,
        roundBar: (Double) -> Double,
        settings: AppSettings,
        history: List<LoggedLiftSession>,
        currentRoutineId: String?,
    ): List<SetSeed> {
        val active = activeHistory(history, settings)
        val scoped = currentRoutineId?.let { id ->
            val prefix = id.substringBefore("__") + "__"
            active.filter { it.routineId?.startsWith(prefix) == true && completedWorkingSets(it).isNotEmpty() }
        }.orEmpty()
        val sessions = when {
            scoped.isNotEmpty() -> scoped.sortedByDescending { it.startedAt }
            settings.programStartedAt == 0L || currentRoutineId == null ->
                active.filter { completedWorkingSets(it).isNotEmpty() }.sortedByDescending { it.startedAt }
            else -> emptyList()
        }

        val nextWeight = if (sessions.isEmpty()) {
            seedWorkingWeightKg(exerciseId, targetReps, settings, history, roundBar)
        } else {
            val workingPrev = completedWorkingSets(sessions.first())
            val prevWeight = workingPrev.maxOfOrNull { it.weightKg } ?: 0.0
            val succeeded = workingPrev.size >= targetSets && workingPrev.all { it.reps >= targetReps }

            // 3 consecutive misses at the same weight triggers a 10% deload
            val consecutiveMisses = if (!succeeded && prevWeight > 0.0) {
                sessions.takeWhile { s ->
                    val work = completedWorkingSets(s)
                    val w = work.maxOfOrNull { it.weightKg } ?: 0.0
                    val passed = work.size >= targetSets && work.all { it.reps >= targetReps }
                    !passed && abs(w - prevWeight) < 0.5
                }.size
            } else 0

            val deloadThreshold = settings.lpMissDeloadThreshold
            when {
                prevWeight <= 0.0 -> 0.0
                succeeded -> roundBar(prevWeight + smallIncrementKg(exerciseId, unit, settings.progressionMicroStep))
                deloadThreshold > 0 && consecutiveMisses >= deloadThreshold -> roundBar(prevWeight * 0.90)
                else -> prevWeight
            }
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

    private fun greyskullSets(
        exerciseId: String,
        targetSets: Int,
        targetReps: Int,
        unit: WeightUnit,
        roundBar: (Double) -> Double,
        settings: AppSettings,
        history: List<LoggedLiftSession>,
        currentRoutineId: String?,
    ): List<SetSeed> {
        val active = activeHistory(history, settings)
        val scoped = currentRoutineId?.let { id ->
            val prefix = id.substringBefore("__") + "__"
            active.filter { it.routineId?.startsWith(prefix) == true && completedWorkingSets(it).isNotEmpty() }
        }.orEmpty()
        val last = when {
            scoped.isNotEmpty() -> scoped.maxByOrNull { it.startedAt }
            settings.programStartedAt == 0L || currentRoutineId == null ->
                active.filter { completedWorkingSets(it).isNotEmpty() }.maxByOrNull { it.startedAt }
            else -> null
        }

        val inc = smallIncrementKg(exerciseId, unit, settings.progressionMicroStep)
        val nextWeight = if (last == null) {
            seedWorkingWeightKg(exerciseId, targetReps, settings, history, roundBar)
        } else {
            val work = completedWorkingSets(last)
            val prevWeight = work.maxOfOrNull { it.weightKg } ?: 0.0
            val amrapReps = work.lastOrNull()?.reps ?: 0
            val passedAll = work.size >= targetSets && work.all { it.reps >= targetReps }
            when {
                prevWeight <= 0.0 -> 0.0
                !passedAll -> roundBar(prevWeight * 0.90) // GSLP resets 10% immediately on missing <5
                amrapReps >= 10 -> roundBar(prevWeight + inc * 2.0) // 10+ on AMRAP earns a double jump
                else -> roundBar(prevWeight + inc)
            }
        }
        val warmups = if (nextWeight > 0.0) {
            listOf(
                SetSeed(SetType.WARMUP, roundBar(nextWeight * 0.50), 5),
                SetSeed(SetType.WARMUP, roundBar(nextWeight * 0.75), 3),
            )
        } else emptyList()
        val working = List(targetSets) { i ->
            SetSeed(if (i == targetSets - 1) SetType.FAILURE else SetType.NORMAL, nextWeight, targetReps)
        }
        return warmups + working
    }

    private fun gzclStagedSets(
        exerciseId: String,
        stages: List<Pair<Int, Int>>,
        amrap: Boolean,
        isT2: Boolean,
        unit: WeightUnit,
        roundBar: (Double) -> Double,
        settings: AppSettings,
        history: List<LoggedLiftSession>,
        currentRoutineId: String?,
    ): List<SetSeed> {
        val active = activeHistory(history, settings)
        val exact = currentRoutineId?.let { id ->
            active.filter { it.routineId == id && completedWorkingSets(it).isNotEmpty() }
        }.orEmpty()
        val matching = when {
            exact.isNotEmpty() -> exact.sortedBy { it.startedAt }
            settings.programStartedAt == 0L || currentRoutineId == null ->
                active.filter { s ->
                    val work = completedWorkingSets(s)
                    if (work.isEmpty()) return@filter false
                    if (isT2) work.any { it.reps >= 6 } else work.any { it.reps <= 6 }
                }.sortedBy { it.startedAt }
            else -> emptyList()
        }

        if (matching.isEmpty()) {
            val initialIdx = if (settings.programStartMode == ProgramStartMode.FRESH_1RM) {
                0
            } else {
                (if (isT2) settings.gzclStartT2Stage else settings.gzclStartT1Stage).coerceIn(0, stages.lastIndex)
            }
            val (sets, reps) = stages[initialIdx]
            val seedWeight = seedWorkingWeightKg(exerciseId, reps, settings, history, roundBar)
            val warmups = if (seedWeight > 0.0) {
                listOf(SetSeed(SetType.WARMUP, roundBar(seedWeight * 0.60), 5))
            } else emptyList()
            val working = List(sets) { i ->
                SetSeed(if (amrap && i == sets - 1) SetType.FAILURE else SetType.NORMAL, seedWeight, reps)
            }
            return warmups + working
        }

        var stageIdx = -1
        var nextWeight = 0.0
        var lastStage0SuccessWeight = 0.0
        val inc = gzclIncrementKg(exerciseId, unit, settings.progressionMicroStep)
        val t1ResetFactor = settings.gzclT1ResetPercent.coerceIn(75, 95) / 100.0

        for (s in matching) {
            val work = completedWorkingSets(s)
            val prevWeight = work.maxOf { it.weightKg }
            if (stageIdx < 0) {
                stageIdx = inferInitialGzclStage(work, isT2)
            }
            val (reqSets, reqReps) = stages[stageIdx]
            val passed = work.size >= reqSets && work.all { it.reps >= reqReps }
            if (passed) {
                if (stageIdx == 0) lastStage0SuccessWeight = prevWeight
                nextWeight = roundBar(prevWeight + inc)
            } else if (stageIdx < stages.lastIndex) {
                stageIdx += 1
                nextWeight = prevWeight
            } else {
                stageIdx = 0
                nextWeight = if (isT2) {
                    if (lastStage0SuccessWeight > 0.0) roundBar(lastStage0SuccessWeight + inc)
                    else roundBar(prevWeight * 0.80)
                } else {
                    roundBar(prevWeight * t1ResetFactor)
                }
            }
        }

        val (targetSets, targetReps) = stages[stageIdx]
        val warmups = if (nextWeight > 0.0) {
            listOf(SetSeed(SetType.WARMUP, roundBar(nextWeight * 0.60), 5))
        } else emptyList()
        val working = List(targetSets) { i ->
            SetSeed(if (amrap && i == targetSets - 1) SetType.FAILURE else SetType.NORMAL, nextWeight, targetReps)
        }
        return warmups + working
    }

    private fun inferInitialGzclStage(work: List<LoggedSetSnapshot>, isT2: Boolean): Int {
        val maxReps = work.maxOfOrNull { it.reps } ?: 0
        return if (isT2) {
            when {
                maxReps <= 6 -> 2
                maxReps <= 8 -> 1
                else -> 0
            }
        } else {
            when {
                work.size >= 8 && maxReps <= 2 -> 2
                work.size == 6 || maxReps == 2 -> 1
                else -> 0
            }
        }
    }

    private fun madcowTopWeightKg(
        exerciseId: String,
        unit: WeightUnit,
        roundBar: (Double) -> Double,
        settings: AppSettings,
        history: List<LoggedLiftSession>,
        forDay: String,
    ): Double {
        val monId = routineId(PresetProgram.MADCOW_5X5, "mon")
        val friId = routineId(PresetProgram.MADCOW_5X5, "fri")
        val active = activeHistory(history, settings)
        val ordered = active.sortedByDescending { it.startedAt }
        val lastFri = ordered.firstOrNull { it.routineId == friId }
        val lastMon = ordered.firstOrNull { it.routineId == monId }

        val friDate = lastFri?.startedAt ?: 0L
        val monDate = lastMon?.startedAt ?: 0L

        if (forDay == "mon") {
            if (lastFri != null && friDate >= monDate) {
                val friWork = completedWorkingSets(lastFri)
                // Triple is set index 4 (5th working set) before backoff
                val triple = friWork.getOrNull(4)
                val tripleW = triple?.weightKg ?: friWork.maxOfOrNull { it.weightKg } ?: 0.0
                if (tripleW > 0.0 && (triple == null || triple.reps >= 3)) return roundBar(tripleW)
                if (tripleW > 0.0) return tripleW
            }
            if (lastMon != null) {
                val monWork = completedWorkingSets(lastMon)
                val topW = monWork.maxOfOrNull { it.weightKg } ?: 0.0
                if (topW > 0.0) return roundBar(topW * 1.025)
            }
        } else if (lastMon != null && monDate >= friDate) {
            val topW = completedWorkingSets(lastMon).maxOfOrNull { it.weightKg } ?: 0.0
            if (topW > 0.0) return topW
        }

        val seeded = seedWorkingWeightKg(exerciseId, 5, settings, history, roundBar)
        if (seeded > 0.0) return seeded
        if (settings.programStartedAt > 0L) return 0.0

        // Legacy fallback when no explicit switch occurred
        val fallbackTop = ordered.asSequence()
            .flatMap { completedWorkingSets(it).asSequence() }
            .filter { it.reps in 1..5 }
            .map { it.weightKg }
            .firstOrNull() ?: 0.0
        return if (fallbackTop > 0.0 && forDay == "mon") roundBar(fallbackTop + smallIncrementKg(exerciseId, unit)) else fallbackTop
    }

    private fun madcowMonSets(
        exerciseId: String,
        unit: WeightUnit,
        roundBar: (Double) -> Double,
        settings: AppSettings,
        history: List<LoggedLiftSession>,
    ): List<SetSeed> {
        val top = madcowTopWeightKg(exerciseId, unit, roundBar, settings, history, "mon")
        val pcts = listOf(0.50, 0.625, 0.75, 0.875, 1.00)
        return pcts.map { pct -> SetSeed(SetType.NORMAL, if (top > 0.0) roundBar(top * pct) else 0.0, 5) }
    }

    private fun madcowWedSets(
        exerciseId: String,
        unit: WeightUnit,
        roundBar: (Double) -> Double,
        settings: AppSettings,
        history: List<LoggedLiftSession>,
    ): List<SetSeed> {
        if (exerciseId == "barbell_back_squat") {
            val monTop = madcowTopWeightKg(exerciseId, unit, roundBar, settings, history, "wed")
            val pcts = listOf(0.50, 0.625, 0.75, 0.75)
            return pcts.map { pct -> SetSeed(SetType.NORMAL, if (monTop > 0.0) roundBar(monTop * pct) else 0.0, 5) }
        }
        val wedId = routineId(PresetProgram.MADCOW_5X5, "wed")
        val active = activeHistory(history, settings)
        val lastWed = active.filter { it.routineId == wedId && completedWorkingSets(it).isNotEmpty() }
            .maxByOrNull { it.startedAt }
        val wedWork = lastWed?.let(::completedWorkingSets).orEmpty()
        val prevTop = wedWork.maxOfOrNull { it.weightKg } ?: 0.0
        val passed = wedWork.size >= 4 && wedWork.all { it.reps >= 5 }
        val top = when {
            prevTop > 0.0 && passed -> roundBar(prevTop + smallIncrementKg(exerciseId, unit, settings.progressionMicroStep))
            prevTop > 0.0 -> prevTop
            else -> madcowTopWeightKg(exerciseId, unit, roundBar, settings, history, "wed")
        }
        val pcts = listOf(0.625, 0.75, 0.875, 1.00)
        return pcts.map { pct -> SetSeed(SetType.NORMAL, if (top > 0.0) roundBar(top * pct) else 0.0, 5) }
    }

    private fun madcowFriSets(
        exerciseId: String,
        unit: WeightUnit,
        roundBar: (Double) -> Double,
        settings: AppSettings,
        history: List<LoggedLiftSession>,
    ): List<SetSeed> {
        val monTop = madcowTopWeightKg(exerciseId, unit, roundBar, settings, history, "fri")
        fun w(pct: Double) = if (monTop > 0.0) roundBar(monTop * pct) else 0.0
        return listOf(
            SetSeed(SetType.NORMAL, w(0.50), 5),
            SetSeed(SetType.NORMAL, w(0.625), 5),
            SetSeed(SetType.NORMAL, w(0.75), 5),
            SetSeed(SetType.NORMAL, w(0.875), 5),
            SetSeed(SetType.NORMAL, w(1.025), 3),
            SetSeed(SetType.NORMAL, w(0.75), 8),
        )
    }

    private fun buildNsunsT1Sets(
        tmKg: Double,
        roundBar: (Double) -> Double,
    ): List<SetSeed> {
        fun w(pct: Double) = if (tmKg > 0.0) roundBar(tmKg * pct) else 0.0
        val scheme = listOf(
            Triple(0.75, 5, SetType.NORMAL),
            Triple(0.85, 3, SetType.NORMAL),
            Triple(0.95, 1, SetType.FAILURE),
            Triple(0.90, 3, SetType.NORMAL),
            Triple(0.85, 3, SetType.NORMAL),
            Triple(0.80, 3, SetType.NORMAL),
            Triple(0.75, 5, SetType.NORMAL),
            Triple(0.70, 5, SetType.NORMAL),
            Triple(0.65, 5, SetType.FAILURE),
        )
        val warmups = if (tmKg > 0.0) {
            listOf(SetSeed(SetType.WARMUP, w(0.40), 5), SetSeed(SetType.WARMUP, w(0.55), 3))
        } else emptyList()
        return warmups + scheme.map { (pct, reps, type) -> SetSeed(type, w(pct), reps) }
    }

    private fun resolveNsunsT2TmKg(
        exerciseId: String,
        settings: AppSettings,
        exerciseHistory: List<LoggedLiftSession>,
    ): Double {
        val mappedId = when (exerciseId) {
            "romanian_deadlift" -> "conventional_deadlift"
            "close_grip_bench_press" -> "barbell_bench_press"
            "front_squat" -> "barbell_back_squat"
            else -> exerciseId
        }
        val mappedTm = settings.trainingMaxKg[mappedId]?.takeIf { it > 0.0 }
            ?: settings.programOneRmKg[mappedId]?.takeIf { it > 0.0 }?.let { oneRm ->
                oneRm * if (settings.programStartMode == ProgramStartMode.FRESH_1RM) 0.85 else 0.90
            }
        return mappedTm ?: resolveTrainingMaxKg(exerciseId, settings, exerciseHistory)
    }

    private fun buildNsunsT2Sets(
        tmKg: Double,
        roundBar: (Double) -> Double,
    ): List<SetSeed> {
        fun w(pct: Double) = if (tmKg > 0.0) roundBar(tmKg * pct) else 0.0
        val scheme = listOf(
            0.50 to 6,
            0.60 to 5,
            0.70 to 3,
            0.70 to 5,
            0.70 to 7,
            0.70 to 4,
            0.70 to 6,
            0.70 to 8,
        )
        return scheme.map { (pct, reps) -> SetSeed(SetType.NORMAL, w(pct), reps) }
    }

    private fun doubleProgressionSets(
        exerciseId: String,
        targetSets: Int,
        repsMin: Int,
        repsMax: Int,
        unit: WeightUnit,
        roundBar: (Double) -> Double,
        settings: AppSettings,
        history: List<LoggedLiftSession>,
        previousFallback: List<LoggedSetSnapshot>,
    ): List<SetSeed> {
        val topReps = repsMax.coerceAtLeast(repsMin)
        val isCoreBarbell = exerciseId in CORE_LIFTS.map { it.first }
        val active = activeHistory(history, settings)
        val activeWork = active.sortedByDescending { it.startedAt }
            .firstOrNull { completedWorkingSets(it).isNotEmpty() }
            ?.let(::completedWorkingSets)

        val nextWeight: Double
        val nextReps: Int
        if (activeWork != null) {
            val prevWeight = activeWork.maxOfOrNull { it.weightKg } ?: 0.0
            val readyToAdvance = if (settings.doubleProgressionStrict) {
                activeWork.size >= targetSets && activeWork.all { it.reps >= topReps }
            } else {
                (activeWork.firstOrNull()?.reps ?: 0) >= topReps
            }
            val step = smallIncrementKg(exerciseId, unit, settings.progressionMicroStep)
            nextWeight = when {
                prevWeight <= 0.0 -> 0.0
                readyToAdvance -> roundDisplayIncrementKg(prevWeight, step)
                else -> prevWeight
            }
            nextReps = when {
                activeWork.isEmpty() || readyToAdvance -> repsMin
                else -> ((activeWork.minOf { it.reps } + 1)).coerceIn(repsMin, topReps)
            }
        } else {
            val isFresh = settings.programStartedAt > 0L && settings.programStartMode == ProgramStartMode.FRESH_1RM
            val fallbackKg = previousFallback.filter { it.type != SetType.WARMUP && it.weightKg > 0.0 }.maxOfOrNull { it.weightKg } ?: 0.0
            nextWeight = when {
                isFresh && isCoreBarbell -> seedWorkingWeightKg(exerciseId, repsMin, settings, history, roundBar)
                isFresh -> 0.0
                isCoreBarbell -> seedWorkingWeightKg(exerciseId, repsMin, settings, history, roundBar).takeIf { it > 0.0 } ?: fallbackKg
                else -> fallbackKg
            }
            nextReps = repsMin
        }

        val warmups = if (isCoreBarbell && nextWeight > 0.0) {
            listOf(SetSeed(SetType.WARMUP, roundBar(nextWeight * 0.60), 5))
        } else emptyList()
        return warmups + List(targetSets) { SetSeed(SetType.NORMAL, nextWeight, nextReps) }
    }

    private fun gzclIncrementKg(exerciseId: String, unit: WeightUnit, micro: Boolean = false): Double {
        val isLower = exerciseId == "barbell_back_squat" || exerciseId == "conventional_deadlift"
        val base = when (unit) {
            WeightUnit.LB -> if (isLower) WeightUnit.LB.toKg(10.0) else WeightUnit.LB.toKg(5.0)
            WeightUnit.KG -> if (isLower) 5.0 else 2.5
        }
        return if (micro) base * 0.5 else base
    }
}
