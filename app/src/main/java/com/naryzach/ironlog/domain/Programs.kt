package com.naryzach.ironlog.domain

import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.SetType
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.data.db.ProgramEntity
import com.naryzach.ironlog.data.db.SetEntity
import com.naryzach.ironlog.data.settings.AppSettings
import com.naryzach.ironlog.data.settings.Defaults
import com.naryzach.ironlog.data.settings.PlateInventory
import com.naryzach.ironlog.data.settings.ProgramStartMode
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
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

@Serializable
enum class ExerciseScheme(val label: String, val hint: String) {
    LP_3X5("Linear Progression (3×5)", "Add weight each workout; 10% deload after consecutive misses"),
    LP_5X5("Linear Progression (5×5)", "Add weight each workout; 10% deload after consecutive misses"),
    GSLP_AMRAP("Greyskull AMRAP", "Final set AMRAP; +2× jump at 10+ reps, 10% deload under 5"),
    GZCL_T1("GZCL T1 (Heavy)", "Stages 5×3+ → 6×2+ → 10×1+, then resets to T1 %"),
    GZCL_T2("GZCL T2 (Volume)", "Stages 3×10 → 3×8 → 3×6, then resets above best 3×10"),
    GZCL_T3("GZCL T3 (Assistance)", "High-rep AMRAP; advances when last set hits 25+ reps"),
    TM_MON_VOLUME("Texas Method · Mon Volume", "5×5 at configurable % of last Friday PR"),
    TM_WED_RECOVERY_SQUAT("Texas Method · Wed Light Squat", "Light 2×5 recovery @ 80% of Monday"),
    TM_WED_RECOVERY_PRESS("Texas Method · Wed Alternating Press", "3×5 alternating light/progressing press"),
    TM_FRI_INTENSITY("Texas Method · Fri PR 1×5", "Heavy top set +5 lb over previous Friday"),
    MADCOW_MON("Madcow · Mon Ramped 5×5", "Ramped 5×5 building up to Monday top set"),
    MADCOW_WED("Madcow · Wed Light", "4×5 recovery day"),
    MADCOW_FRI("Madcow · Fri PR Triple", "4×5 ramp + 1×3 PR + 1×8 backoff"),
    W531_AMRAP("5/3/1 Main (AMRAP)", "Weekly 65/75/85 → 70/80/90 → 75/85/95% TM + PR AMRAP"),
    W531_5S_PRO_FSL("5/3/1 5s PRO + FSL", "5 reps on main sets + 5×5 First Set Last"),
    W531_AMRAP_FSL("5/3/1 AMRAP + FSL", "Main PR set + 5×5 First Set Last"),
    W531_BBB("5/3/1 Boring But Big (5×10)", "Main 5/3/1 sets + 5×10 @ 50% TM"),
    W531_5S_PRO("5/3/1 5s PRO", "5 reps across all main %TM sets"),
    W531_OPPOSE_5X5("5/3/1 Opposing 5×5 @ 85%", "Supplemental 5×5 @ 85% TM"),
    NSUNS_T1("nSuns T1 Pyramid", "9-set %TM pyramid with heavy 1+ AMRAP"),
    NSUNS_T2("nSuns T2 Compound", "8-set %TM opposing compound volume"),
    DOUBLE_PROGRESSION("Double Progression", "Push reps within range, then increase weight"),
    ASSISTANCE("Standard / Assistance", "Uses your last workout's weights & reps"),
    ;

    val usesTrainingMax: Boolean
        get() = this == W531_AMRAP || this == W531_5S_PRO_FSL || this == W531_AMRAP_FSL ||
            this == W531_BBB || this == W531_5S_PRO || this == W531_OPPOSE_5X5 ||
            this == NSUNS_T1 || this == NSUNS_T2

    val usesFiveThreeOneCycle: Boolean
        get() = this == W531_AMRAP || this == W531_5S_PRO_FSL || this == W531_AMRAP_FSL ||
            this == W531_BBB || this == W531_5S_PRO || this == W531_OPPOSE_5X5
}

@Serializable
enum class StageAdvanceTrigger(val label: String, val description: String) {
    ON_FAIL("Switch on miss", "Move to the next subroutine whenever target sets/reps are missed (e.g. GZCLP)"),
    ON_STALL("Switch on stall", "Move to the next subroutine after repeated misses at the same weight"),
    EACH_SESSION("Rotate every workout", "Advance to the next subroutine after each completed session (weekly waves)"),
}

@Serializable
data class ProgramStage(
    val label: String = "",
    val targetSets: Int = 5,
    val reps: Int = 3,
    val repsMax: Int = reps,
    val lastSetAmrap: Boolean = false,
    /** Optional set-by-set / percentage plan (uses [SetPlan] syntax: % 1RM, % TM, % TW, or fixed kg). */
    val setPlan: String? = null,
    val advanceTrigger: StageAdvanceTrigger = StageAdvanceTrigger.ON_FAIL,
    /** Consecutive misses required before switching when [advanceTrigger] is [StageAdvanceTrigger.ON_STALL]. */
    val stallSessions: Int = 3,
    /** Percentage of current working weight carried into the next stage on switch (e.g. 90 for -10%; null keeps 100%). */
    val nextStageWeightPercent: Int? = null,
)

@Serializable
data class PresetExercise(
    val exerciseId: String,
    val targetSets: Int,
    val repsMin: Int,
    val repsMax: Int,
    val restSeconds: Int,
    val scheme: ExerciseScheme,
    val notes: String = "",
    /** Optional custom set-by-set / percentage plan for single-stage Detailed mode (encoded with [SetPlan]). */
    val setPlan: String? = null,
    /** Optional ordered subroutine chain (e.g. GZCLP 5×3+ → 6×2+ → 10×1+, 5/3/1 Weeks 1–4, or LP 5×5 → 3×5 → 3×3). */
    val stages: List<ProgramStage> = emptyList(),
    /** Reset weight % when looping from the final stage back to Stage 1 (e.g. 85 = 85%; null stays on final stage). */
    val finalStageResetPercent: Int? = null,
    /** GZCL T2 style reset: reset slightly above last passed Stage 1 weight when available. */
    val resetAboveLastStage0Pass: Boolean = false,
    /** Add weight automatically on passing sessions when stages use load-based progression. */
    val incrementOnPass: Boolean = true,
    /** Optional Training Max / base bump (kg) added each time an [StageAdvanceTrigger.EACH_SESSION] cycle wraps. */
    val cycleWeightBumpKg: Double? = null,
    /** Start an [StageAdvanceTrigger.EACH_SESSION] cycle from `settings.fiveThreeOneWeek` when history is empty. */
    val useGlobalFiveThreeOneWeek: Boolean = false,
    /** Scope logged session lookup to this specific routine day (true) or any day in the same program (false). */
    val scopeToRoutineDay: Boolean = true,
    /** Automatically adjust effective TM based on heavy 1+ AMRAP set performance (nSuns style). */
    val autoAdjustTmFromAmrap: Boolean = false,
) {
    val usesTrainingMax: Boolean
        get() = scheme.usesTrainingMax ||
            setPlanUsesTrainingMax(setPlan) ||
            stages.any { setPlanUsesTrainingMax(it.setPlan) }

    val usesFiveThreeOneCycle: Boolean
        get() = scheme.usesFiveThreeOneCycle || useGlobalFiveThreeOneWeek

    val isAdvancedConfigured: Boolean
        get() = setPlan != null || stages.isNotEmpty()
}

private fun setPlanUsesTrainingMax(plan: String?): Boolean =
    SetPlan.decode(plan)?.any { it.oneRmPercent != null && it.percentBase == PercentBase.TRAINING_MAX } == true

@Serializable
data class PresetDay(
    val id: String,
    val name: String,
    val notes: String = "",
    val exercises: List<PresetExercise> = emptyList(),
)

data class ProgramInfo(
    val id: String,
    val label: String,
    val group: String,
    val summary: String,
    val days: List<PresetDay>,
    val usesTrainingMax: Boolean,
    val usesFiveThreeOneCycle: Boolean,
    val isBuiltIn: Boolean,
    val isModified: Boolean = false,
    val isRemoved: Boolean = false,
) {
    val fullLabel: String
        get() = if (group == "5/3/1" && !label.startsWith("5/3/1")) "5/3/1 · $label" else label

    val builtInPreset: PresetProgram?
        get() = PresetProgram.entries.firstOrNull { it.id == id }
}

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

    private val programJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Volatile
    private var userOverrides: Map<String, ProgramEntity> = emptyMap()

    fun setOverrides(list: List<ProgramEntity>) {
        userOverrides = list.associateBy { it.id }
    }

    fun encodeDays(days: List<PresetDay>): String =
        programJson.encodeToString(ListSerializer(PresetDay.serializer()), days)

    fun decodeDays(text: String): List<PresetDay> =
        runCatching { programJson.decodeFromString(ListSerializer(PresetDay.serializer()), text) }.getOrDefault(emptyList())

    fun PresetProgram.toProgramInfo(override: ProgramEntity? = null): ProgramInfo {
        if (override != null) {
            val days = decodeDays(override.daysJson).ifEmpty { daysFor(this) }
            val usesTm = days.any { d -> d.exercises.any { it.usesTrainingMax } } || usesTrainingMax
            val uses531 = days.any { d -> d.exercises.any { it.usesFiveThreeOneCycle } } || usesFiveThreeOneCycle
            return ProgramInfo(
                id = id,
                label = override.name.ifBlank { label },
                group = override.groupName.ifBlank { group },
                summary = override.summary,
                days = days,
                usesTrainingMax = usesTm,
                usesFiveThreeOneCycle = uses531,
                isBuiltIn = true,
                isModified = !override.isRemoved,
                isRemoved = override.isRemoved,
            )
        }
        return ProgramInfo(
            id = id,
            label = label,
            group = group,
            summary = summary,
            days = daysFor(this),
            usesTrainingMax = usesTrainingMax,
            usesFiveThreeOneCycle = usesFiveThreeOneCycle,
            isBuiltIn = true,
            isModified = false,
            isRemoved = false,
        )
    }

    fun ProgramEntity.toProgramInfo(): ProgramInfo {
        val builtIn = PresetProgram.entries.firstOrNull { it.id == id }
        if (builtIn != null) return builtIn.toProgramInfo(this)
        val days = decodeDays(daysJson)
        return ProgramInfo(
            id = id,
            label = name,
            group = groupName.ifBlank { "Custom" },
            summary = summary,
            days = days,
            usesTrainingMax = days.any { d -> d.exercises.any { it.usesTrainingMax } },
            usesFiveThreeOneCycle = days.any { d -> d.exercises.any { it.usesFiveThreeOneCycle } },
            isBuiltIn = false,
            isModified = false,
            isRemoved = isRemoved,
        )
    }

    fun catalog(
        overrides: List<ProgramEntity> = userOverrides.values.toList(),
        includeRemoved: Boolean = false,
    ): List<ProgramInfo> {
        val byId = overrides.associateBy { it.id }
        val builtIns = PresetProgram.entries.map { it.toProgramInfo(byId[it.id]) }
            .filter { includeRemoved || !it.isRemoved }
        val builtInIds = PresetProgram.entries.mapTo(HashSet()) { it.id }
        val custom = overrides
            .filter { !it.isBuiltIn && it.id !in builtInIds && (includeRemoved || !it.isRemoved) }
            .sortedBy { it.name.lowercase() }
            .map { it.toProgramInfo() }
        return builtIns + custom
    }

    fun findProgram(
        programId: String?,
        overrides: List<ProgramEntity> = userOverrides.values.toList(),
        includeRemoved: Boolean = false,
    ): ProgramInfo? =
        programId?.let { id -> catalog(overrides, includeRemoved).firstOrNull { it.id == id } }

    fun routineId(programId: String, dayId: String): String = "$PREFIX${programId}__$dayId"

    fun routineId(program: PresetProgram, dayId: String): String = routineId(program.id, dayId)

    fun isPresetRoutine(routineId: String?): Boolean = routineId?.startsWith(PREFIX) == true

    fun lookup(
        routineId: String?,
        overrides: List<ProgramEntity> = userOverrides.values.toList(),
    ): Pair<ProgramInfo, PresetDay>? {
        if (routineId == null || !routineId.startsWith(PREFIX)) return null
        val rest = routineId.removePrefix(PREFIX)
        val sep = rest.indexOf("__")
        if (sep <= 0) return null
        val progId = rest.substring(0, sep)
        val dayId = rest.substring(sep + 2)
        val program = findProgram(progId, overrides, includeRemoved = true) ?: return null
        val day = program.days.firstOrNull { it.id == dayId } ?: return null
        return program to day
    }

    fun daysFor(program: PresetProgram): List<PresetDay> = when (program) {
        PresetProgram.STARTING_STRENGTH -> listOf(
            PresetDay(
                id = "a",
                name = "Starting Strength · Day A",
                notes = "Alternate A and B 3x/week. Add 5 lb (10 lb Deadlift) when all working reps are completed.",
                exercises = listOf(
                    PresetExercise("barbell_back_squat", 3, 5, 5, 180, ExerciseScheme.LP_3X5, "3x5 linear progression", scopeToRoutineDay = false),
                    PresetExercise("barbell_bench_press", 3, 5, 5, 180, ExerciseScheme.LP_3X5, "3x5 linear progression", scopeToRoutineDay = false),
                    PresetExercise("conventional_deadlift", 1, 5, 5, 240, ExerciseScheme.LP_3X5, "1x5 heavy working set", scopeToRoutineDay = false),
                ),
            ),
            PresetDay(
                id = "b",
                name = "Starting Strength · Day B",
                notes = "Alternate A and B 3x/week. Add 5 lb when all working reps are completed.",
                exercises = listOf(
                    PresetExercise("barbell_back_squat", 3, 5, 5, 180, ExerciseScheme.LP_3X5, "3x5 linear progression", scopeToRoutineDay = false),
                    PresetExercise("overhead_press", 3, 5, 5, 180, ExerciseScheme.LP_3X5, "3x5 linear progression", scopeToRoutineDay = false),
                    PresetExercise("barbell_row", 3, 5, 5, 150, ExerciseScheme.LP_3X5, "3x5 Pendlay / barbell row (or chin-ups)", scopeToRoutineDay = false),
                ),
            ),
        )

        PresetProgram.GZCLP -> listOf(
            PresetDay(
                id = "a1",
                name = "GZCLP · Day A1",
                notes = "T1: 5x3+ → 6x2+ → 10x1+ → reset 85%. T2: 3x10 → 3x8 → 3x6 → reset. T3: 3x15+ (25+ last set).",
                exercises = listOf(
                    gzclT1Exercise("barbell_back_squat", 180),
                    gzclT2Exercise("barbell_bench_press", 120),
                    PresetExercise("lat_pulldown", 3, 15, 15, 90, ExerciseScheme.GZCL_T3, "T3 3x15+ (AMRAP last set)"),
                ),
            ),
            PresetDay(
                id = "b1",
                name = "GZCLP · Day B1",
                notes = "T1: 5x3+ → 6x2+ → 10x1+ → reset 85%. T2: 3x10 → 3x8 → 3x6 → reset. T3: 3x15+ (25+ last set).",
                exercises = listOf(
                    gzclT1Exercise("overhead_press", 180),
                    gzclT2Exercise("conventional_deadlift", 150),
                    PresetExercise("dumbbell_row", 3, 15, 15, 90, ExerciseScheme.GZCL_T3, "T3 3x15+ (AMRAP last set)"),
                ),
            ),
            PresetDay(
                id = "a2",
                name = "GZCLP · Day A2",
                notes = "T1: 5x3+ → 6x2+ → 10x1+ → reset 85%. T2: 3x10 → 3x8 → 3x6 → reset. T3: 3x15+ (25+ last set).",
                exercises = listOf(
                    gzclT1Exercise("barbell_bench_press", 180),
                    gzclT2Exercise("barbell_back_squat", 150),
                    PresetExercise("lat_pulldown", 3, 15, 15, 90, ExerciseScheme.GZCL_T3, "T3 3x15+ (AMRAP last set)"),
                ),
            ),
            PresetDay(
                id = "b2",
                name = "GZCLP · Day B2",
                notes = "T1: 5x3+ → 6x2+ → 10x1+ → reset 85%. T2: 3x10 → 3x8 → 3x6 → reset. T3: 3x15+ (25+ last set).",
                exercises = listOf(
                    gzclT1Exercise("conventional_deadlift", 210),
                    gzclT2Exercise("overhead_press", 120),
                    PresetExercise("dumbbell_row", 3, 15, 15, 90, ExerciseScheme.GZCL_T3, "T3 3x15+ (AMRAP last set)"),
                ),
            ),
        )

        PresetProgram.STRONGLIFTS_5X5 -> listOf(
            PresetDay(
                id = "a",
                name = "StrongLifts 5x5 · Workout A",
                notes = "Alternate A and B 3x/week. Add 5 lb on 5x5; auto-steps 5x5 → 3x5 → 3x3 (-10%) on stalls.",
                exercises = listOf(
                    strongLiftsExercise("barbell_back_squat", 180),
                    strongLiftsExercise("barbell_bench_press", 180),
                    strongLiftsExercise("barbell_row", 150, "5x5 Pendlay / barbell row (steps down on stall)"),
                ),
            ),
            PresetDay(
                id = "b",
                name = "StrongLifts 5x5 · Workout B",
                notes = "Alternate A and B 3x/week. Add 5 lb (10 lb Deadlift); auto-steps 5x5 → 3x5 → 3x3 (-10%) on stalls.",
                exercises = listOf(
                    strongLiftsExercise("barbell_back_squat", 180),
                    strongLiftsExercise("overhead_press", 180),
                    PresetExercise("conventional_deadlift", 1, 5, 5, 240, ExerciseScheme.LP_5X5, "1x5 heavy working set", scopeToRoutineDay = false),
                ),
            ),
        )

        PresetProgram.GREYSKULL_LP -> listOf(
            PresetDay(
                id = "a",
                name = "Greyskull LP · Day A",
                notes = "Alternate A and B 3x/week. 2x5 + 1x5+ AMRAP. Deload 10% immediately if last set < 5 reps.",
                exercises = listOf(
                    PresetExercise("overhead_press", 3, 5, 5, 180, ExerciseScheme.GSLP_AMRAP, "2x5, 1x5+ (double jump on 10+ reps)", scopeToRoutineDay = false),
                    PresetExercise("chin_up", 3, 5, 8, 120, ExerciseScheme.ASSISTANCE, "2x5, 1x5+ bodyweight / weighted"),
                    PresetExercise("barbell_back_squat", 3, 5, 5, 180, ExerciseScheme.GSLP_AMRAP, "2x5, 1x5+ (double jump on 10+ reps)", scopeToRoutineDay = false),
                ),
            ),
            PresetDay(
                id = "b",
                name = "Greyskull LP · Day B",
                notes = "Alternate A and B 3x/week. 2x5 + 1x5+ AMRAP (1x5+ Deadlift). Deload 10% if < 5 reps.",
                exercises = listOf(
                    PresetExercise("barbell_bench_press", 3, 5, 5, 180, ExerciseScheme.GSLP_AMRAP, "2x5, 1x5+ (double jump on 10+ reps)", scopeToRoutineDay = false),
                    PresetExercise("barbell_row", 3, 5, 5, 150, ExerciseScheme.GSLP_AMRAP, "2x5, 1x5+ (double jump on 10+ reps)", scopeToRoutineDay = false),
                    PresetExercise("conventional_deadlift", 1, 5, 5, 240, ExerciseScheme.GSLP_AMRAP, "1x5+ AMRAP", scopeToRoutineDay = false),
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
            PresetDay("ohp", "5/3/1 Classic · OHP", "Auto-rotating 4-week %TM wave + AMRAP final set + upper push/pull.", listOf(
                fiveThreeOneExercise("overhead_press", 3, 1, 5, 180, ExerciseScheme.W531_AMRAP, "5/3/1 AMRAP final set (auto-waves Wk 1→4)"),
                PresetExercise("chin_up", 5, 8, 12, 90, ExerciseScheme.ASSISTANCE, "50 reps total"),
                PresetExercise("chest_dip", 5, 10, 15, 90, ExerciseScheme.ASSISTANCE, "50 reps total"),
            )),
            PresetDay("dl", "5/3/1 Classic · Deadlift", "Auto-rotating 4-week %TM wave + AMRAP final set + single-leg/core.", listOf(
                fiveThreeOneExercise("conventional_deadlift", 3, 1, 5, 210, ExerciseScheme.W531_AMRAP, "5/3/1 AMRAP final set (auto-waves Wk 1→4)"),
                PresetExercise("hanging_leg_raise", 5, 10, 15, 75, ExerciseScheme.ASSISTANCE, "50 reps total"),
                PresetExercise("barbell_row", 4, 8, 12, 90, ExerciseScheme.ASSISTANCE, "Assistance pull"),
            )),
            PresetDay("bench", "5/3/1 Classic · Bench", "Auto-rotating 4-week %TM wave + AMRAP final set + push/pull.", listOf(
                fiveThreeOneExercise("barbell_bench_press", 3, 1, 5, 180, ExerciseScheme.W531_AMRAP, "5/3/1 AMRAP final set (auto-waves Wk 1→4)"),
                PresetExercise("dumbbell_row", 5, 10, 12, 90, ExerciseScheme.ASSISTANCE, "5x10 per arm"),
                PresetExercise("triceps_pushdown", 4, 12, 15, 75, ExerciseScheme.ASSISTANCE, "Push/arm assistance"),
            )),
            PresetDay("squat", "5/3/1 Classic · Squat", "Auto-rotating 4-week %TM wave + AMRAP final set + leg/core.", listOf(
                fiveThreeOneExercise("barbell_back_squat", 3, 1, 5, 210, ExerciseScheme.W531_AMRAP, "5/3/1 AMRAP final set (auto-waves Wk 1→4)"),
                PresetExercise("lying_leg_curl", 5, 10, 15, 75, ExerciseScheme.ASSISTANCE, "50 reps total"),
                PresetExercise("hanging_leg_raise", 4, 10, 15, 75, ExerciseScheme.ASSISTANCE, "Core assistance"),
            )),
        )

        PresetProgram.FIVE_THREE_ONE_BBB -> listOf(
            PresetDay("ohp", "5/3/1 BBB · OHP", "Auto-rotating %TM main sets + 5x10 @ 50% TM + lats.", listOf(
                fiveThreeOneExercise("overhead_press", 8, 5, 10, 120, ExerciseScheme.W531_BBB, "Main 5/3/1 + 5x10 @ 50% TM"),
                PresetExercise("chin_up", 5, 8, 12, 90, ExerciseScheme.ASSISTANCE, "Lat supersets"),
            )),
            PresetDay("dl", "5/3/1 BBB · Deadlift", "Auto-rotating %TM main sets + 5x10 @ 50% TM + abs.", listOf(
                fiveThreeOneExercise("conventional_deadlift", 8, 5, 10, 150, ExerciseScheme.W531_BBB, "Main 5/3/1 + 5x10 @ 50% TM"),
                PresetExercise("hanging_leg_raise", 5, 10, 15, 75, ExerciseScheme.ASSISTANCE, "5x10-15 abs"),
            )),
            PresetDay("bench", "5/3/1 BBB · Bench", "Auto-rotating %TM main sets + 5x10 @ 50% TM + rows.", listOf(
                fiveThreeOneExercise("barbell_bench_press", 8, 5, 10, 120, ExerciseScheme.W531_BBB, "Main 5/3/1 + 5x10 @ 50% TM"),
                PresetExercise("dumbbell_row", 5, 10, 12, 90, ExerciseScheme.ASSISTANCE, "5x10 rows"),
            )),
            PresetDay("squat", "5/3/1 BBB · Squat", "Auto-rotating %TM main sets + 5x10 @ 50% TM + hamstrings/abs.", listOf(
                fiveThreeOneExercise("barbell_back_squat", 8, 5, 10, 150, ExerciseScheme.W531_BBB, "Main 5/3/1 + 5x10 @ 50% TM"),
                PresetExercise("hanging_leg_raise", 5, 10, 15, 75, ExerciseScheme.ASSISTANCE, "5x10-15 abs"),
            )),
        )

        PresetProgram.FIVE_THREE_ONE_BEGINNERS -> listOf(
            PresetDay("d1", "5/3/1 Beginners · Day 1", "Squat 5/3/1 + 5x5 FSL, Bench 5/3/1 + 5x5 FSL, 50-100 reps assistance.", listOf(
                fiveThreeOneExercise("barbell_back_squat", 8, 5, 5, 150, ExerciseScheme.W531_AMRAP_FSL, "5/3/1 + 5x5 FSL (auto-waves Wk 1→4)"),
                fiveThreeOneExercise("barbell_bench_press", 8, 5, 5, 120, ExerciseScheme.W531_AMRAP_FSL, "5/3/1 + 5x5 FSL (auto-waves Wk 1→4)"),
                PresetExercise("dumbbell_row", 4, 10, 15, 75, ExerciseScheme.ASSISTANCE, "Assistance pull"),
            )),
            PresetDay("d2", "5/3/1 Beginners · Day 2", "Deadlift 5/3/1 + 5x5 FSL, OHP 5/3/1 + 5x5 FSL, assistance.", listOf(
                fiveThreeOneExercise("conventional_deadlift", 8, 5, 5, 150, ExerciseScheme.W531_AMRAP_FSL, "5/3/1 + 5x5 FSL (auto-waves Wk 1→4)"),
                fiveThreeOneExercise("overhead_press", 8, 5, 5, 120, ExerciseScheme.W531_AMRAP_FSL, "5/3/1 + 5x5 FSL (auto-waves Wk 1→4)"),
                PresetExercise("hanging_leg_raise", 4, 10, 15, 75, ExerciseScheme.ASSISTANCE, "Core assistance"),
            )),
            PresetDay("d3", "5/3/1 Beginners · Day 3", "Bench 5/3/1 + 5x5 FSL, Squat 5/3/1 + 5x5 FSL, assistance.", listOf(
                fiveThreeOneExercise("barbell_bench_press", 8, 5, 5, 120, ExerciseScheme.W531_AMRAP_FSL, "5/3/1 + 5x5 FSL (auto-waves Wk 1→4)"),
                fiveThreeOneExercise("barbell_back_squat", 8, 5, 5, 150, ExerciseScheme.W531_AMRAP_FSL, "5/3/1 + 5x5 FSL (auto-waves Wk 1→4)"),
                PresetExercise("chin_up", 4, 8, 12, 75, ExerciseScheme.ASSISTANCE, "Assistance pull"),
            )),
        )

        PresetProgram.FIVE_THREE_ONE_FSL_5S_PRO -> listOf(
            PresetDay("ohp", "5/3/1 5s PRO + FSL · OHP", "5 reps on all 3 main sets + 5x5 FSL @ Week's 1st set %.", listOf(
                fiveThreeOneExercise("overhead_press", 8, 5, 5, 120, ExerciseScheme.W531_5S_PRO_FSL, "5s PRO + 5x5 FSL (auto-waves Wk 1→4)"),
                PresetExercise("chin_up", 4, 8, 12, 90, ExerciseScheme.ASSISTANCE, "25-50 reps pull"),
                PresetExercise("chest_dip", 4, 10, 15, 90, ExerciseScheme.ASSISTANCE, "25-50 reps push"),
            )),
            PresetDay("dl", "5/3/1 5s PRO + FSL · Deadlift", "5 reps on all 3 main sets + 5x5 FSL @ Week's 1st set %.", listOf(
                fiveThreeOneExercise("conventional_deadlift", 8, 5, 5, 150, ExerciseScheme.W531_5S_PRO_FSL, "5s PRO + 5x5 FSL (auto-waves Wk 1→4)"),
                PresetExercise("barbell_row", 4, 8, 12, 90, ExerciseScheme.ASSISTANCE, "25-50 reps pull"),
                PresetExercise("hanging_leg_raise", 4, 10, 15, 75, ExerciseScheme.ASSISTANCE, "25-50 reps core"),
            )),
            PresetDay("bench", "5/3/1 5s PRO + FSL · Bench", "5 reps on all 3 main sets + 5x5 FSL @ Week's 1st set %.", listOf(
                fiveThreeOneExercise("barbell_bench_press", 8, 5, 5, 120, ExerciseScheme.W531_5S_PRO_FSL, "5s PRO + 5x5 FSL (auto-waves Wk 1→4)"),
                PresetExercise("dumbbell_row", 4, 10, 12, 90, ExerciseScheme.ASSISTANCE, "25-50 reps pull"),
                PresetExercise("triceps_pushdown", 4, 12, 15, 75, ExerciseScheme.ASSISTANCE, "25-50 reps push"),
            )),
            PresetDay("squat", "5/3/1 5s PRO + FSL · Squat", "5 reps on all 3 main sets + 5x5 FSL @ Week's 1st set %.", listOf(
                fiveThreeOneExercise("barbell_back_squat", 8, 5, 5, 150, ExerciseScheme.W531_5S_PRO_FSL, "5s PRO + 5x5 FSL (auto-waves Wk 1→4)"),
                PresetExercise("lat_pulldown", 4, 10, 12, 90, ExerciseScheme.ASSISTANCE, "25-50 reps pull"),
                PresetExercise("hanging_leg_raise", 4, 10, 15, 75, ExerciseScheme.ASSISTANCE, "25-50 reps core"),
            )),
        )

        PresetProgram.FIVE_THREE_ONE_1000_AWESOME -> listOf(
            PresetDay("d1", "5/3/1 1000% Awesome · Day 1", "Squat 5s PRO + Bench 5x5 @ 85% TM + assistance.", listOf(
                fiveThreeOneExercise("barbell_back_squat", 3, 5, 5, 180, ExerciseScheme.W531_5S_PRO, "5s PRO main lift (auto-waves Wk 1→4)"),
                fiveThreeOneExercise("barbell_bench_press", 5, 5, 5, 120, ExerciseScheme.W531_OPPOSE_5X5, "5x5 @ 85% TM"),
                PresetExercise("chin_up", 4, 8, 12, 90, ExerciseScheme.ASSISTANCE, "25-50 reps pull"),
            )),
            PresetDay("d2", "5/3/1 1000% Awesome · Day 2", "Deadlift 5s PRO + OHP 5x5 @ 85% TM + assistance.", listOf(
                fiveThreeOneExercise("conventional_deadlift", 3, 5, 5, 210, ExerciseScheme.W531_5S_PRO, "5s PRO main lift (auto-waves Wk 1→4)"),
                fiveThreeOneExercise("overhead_press", 5, 5, 5, 120, ExerciseScheme.W531_OPPOSE_5X5, "5x5 @ 85% TM"),
                PresetExercise("barbell_curl", 4, 10, 12, 75, ExerciseScheme.ASSISTANCE, "25-50 reps curl"),
            )),
            PresetDay("d3", "5/3/1 1000% Awesome · Day 3", "Bench 5s PRO + Squat 5x5 @ 85% TM + assistance.", listOf(
                fiveThreeOneExercise("barbell_bench_press", 3, 5, 5, 180, ExerciseScheme.W531_5S_PRO, "5s PRO main lift (auto-waves Wk 1→4)"),
                fiveThreeOneExercise("barbell_back_squat", 5, 5, 5, 150, ExerciseScheme.W531_OPPOSE_5X5, "5x5 @ 85% TM"),
                PresetExercise("dumbbell_row", 4, 10, 12, 90, ExerciseScheme.ASSISTANCE, "25-50 reps pull"),
            )),
        )

        PresetProgram.NSUNS_531_LP -> listOf(
            PresetDay("d1", "nSuns 5/3/1 · Day 1 (Bench Vol + OHP)", "High-volume Bench pyramid + 8-set OHP T2 + back/arms.", listOf(
                PresetExercise("barbell_bench_press", 9, 3, 8, 150, ExerciseScheme.NSUNS_T1, "9-set %TM pyramid (auto-adjusts TM from 1+ AMRAP)", setPlan = nsunsT1SetPlan("barbell_bench_press"), autoAdjustTmFromAmrap = true),
                PresetExercise("overhead_press", 8, 3, 8, 120, ExerciseScheme.NSUNS_T2, "8-set T2 (50/60/70% TM)", setPlan = nsunsT2SetPlan()),
                PresetExercise("dumbbell_row", 4, 10, 12, 90, ExerciseScheme.ASSISTANCE, "Back assistance"),
            )),
            PresetDay("d2", "nSuns 5/3/1 · Day 2 (Squat + RDL)", "Squat 9-set 1+ pyramid + 8-set Romanian Deadlift + abs.", listOf(
                PresetExercise("barbell_back_squat", 9, 1, 5, 180, ExerciseScheme.NSUNS_T1, "9-set %TM pyramid (auto-adjusts TM from 1+ AMRAP)", setPlan = nsunsT1SetPlan("barbell_back_squat"), autoAdjustTmFromAmrap = true),
                PresetExercise("romanian_deadlift", 8, 3, 8, 120, ExerciseScheme.NSUNS_T2, "8-set T2 @ % Deadlift TM", setPlan = nsunsT2SetPlan()),
                PresetExercise("hanging_leg_raise", 4, 10, 15, 75, ExerciseScheme.ASSISTANCE, "Abs"),
            )),
            PresetDay("d3", "nSuns 5/3/1 · Day 3 (OHP + Close Grip)", "OHP 9-set 1+ pyramid + 8-set Close-Grip Bench + pull.", listOf(
                PresetExercise("overhead_press", 9, 1, 5, 150, ExerciseScheme.NSUNS_T1, "9-set %TM pyramid (auto-adjusts TM from 1+ AMRAP)", setPlan = nsunsT1SetPlan("overhead_press"), autoAdjustTmFromAmrap = true),
                PresetExercise("close_grip_bench_press", 8, 3, 8, 120, ExerciseScheme.NSUNS_T2, "8-set T2 @ % Bench TM", setPlan = nsunsT2SetPlan()),
                PresetExercise("chin_up", 4, 8, 12, 90, ExerciseScheme.ASSISTANCE, "Pull assistance"),
            )),
            PresetDay("d4", "nSuns 5/3/1 · Day 4 (Deadlift + Front Squat)", "Deadlift 9-set 1+ pyramid + 8-set Front Squat + back/abs.", listOf(
                PresetExercise("conventional_deadlift", 9, 1, 5, 180, ExerciseScheme.NSUNS_T1, "9-set %TM pyramid (auto-adjusts TM from 1+ AMRAP)", setPlan = nsunsT1SetPlan("conventional_deadlift"), autoAdjustTmFromAmrap = true),
                PresetExercise("front_squat", 8, 3, 8, 120, ExerciseScheme.NSUNS_T2, "8-set T2 @ % Squat TM", setPlan = nsunsT2SetPlan()),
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

    private fun gzclT1Exercise(exerciseId: String, restSeconds: Int) = PresetExercise(
        exerciseId = exerciseId,
        targetSets = 5,
        repsMin = 3,
        repsMax = 3,
        restSeconds = restSeconds,
        scheme = ExerciseScheme.GZCL_T1,
        notes = "T1 5x3+ → 6x2+ → 10x1+ (auto-stages)",
        stages = listOf(
            ProgramStage("5×3+", 5, 3, 3, lastSetAmrap = true, advanceTrigger = StageAdvanceTrigger.ON_FAIL),
            ProgramStage("6×2+", 6, 2, 2, lastSetAmrap = true, advanceTrigger = StageAdvanceTrigger.ON_FAIL),
            ProgramStage("10×1+", 10, 1, 1, lastSetAmrap = true, advanceTrigger = StageAdvanceTrigger.ON_FAIL),
        ),
        finalStageResetPercent = 85,
        scopeToRoutineDay = true,
    )

    private fun gzclT2Exercise(exerciseId: String, restSeconds: Int) = PresetExercise(
        exerciseId = exerciseId,
        targetSets = 3,
        repsMin = 10,
        repsMax = 10,
        restSeconds = restSeconds,
        scheme = ExerciseScheme.GZCL_T2,
        notes = "T2 3x10 → 3x8 → 3x6 (auto-stages)",
        stages = listOf(
            ProgramStage("3×10", 3, 10, 10, lastSetAmrap = false, advanceTrigger = StageAdvanceTrigger.ON_FAIL),
            ProgramStage("3×8", 3, 8, 8, lastSetAmrap = false, advanceTrigger = StageAdvanceTrigger.ON_FAIL),
            ProgramStage("3×6", 3, 6, 6, lastSetAmrap = false, advanceTrigger = StageAdvanceTrigger.ON_FAIL),
        ),
        finalStageResetPercent = 80,
        resetAboveLastStage0Pass = true,
        scopeToRoutineDay = true,
    )

    private fun strongLiftsExercise(
        exerciseId: String,
        restSeconds: Int,
        notes: String = "5x5 linear progression (steps down on stall)",
    ) = PresetExercise(
        exerciseId = exerciseId,
        targetSets = 5,
        repsMin = 5,
        repsMax = 5,
        restSeconds = restSeconds,
        scheme = ExerciseScheme.LP_5X5,
        notes = notes,
        stages = listOf(
            ProgramStage("5×5", 5, 5, 5, lastSetAmrap = false, advanceTrigger = StageAdvanceTrigger.ON_STALL, stallSessions = 3, nextStageWeightPercent = 90),
            ProgramStage("3×5", 3, 5, 5, lastSetAmrap = false, advanceTrigger = StageAdvanceTrigger.ON_STALL, stallSessions = 3, nextStageWeightPercent = 90),
            ProgramStage("3×3", 3, 3, 3, lastSetAmrap = false, advanceTrigger = StageAdvanceTrigger.ON_STALL, stallSessions = 3),
        ),
        finalStageResetPercent = 85,
        scopeToRoutineDay = false,
    )

    private fun fiveThreeOneExercise(
        exerciseId: String,
        targetSets: Int,
        repsMin: Int,
        repsMax: Int,
        restSeconds: Int,
        scheme: ExerciseScheme,
        notes: String,
    ) = PresetExercise(
        exerciseId = exerciseId,
        targetSets = targetSets,
        repsMin = repsMin,
        repsMax = repsMax,
        restSeconds = restSeconds,
        scheme = scheme,
        notes = notes,
        stages = fiveThreeOneStagesForScheme(scheme),
        incrementOnPass = false,
        useGlobalFiveThreeOneWeek = true,
        scopeToRoutineDay = true,
    )

    fun fiveThreeOneStagesForScheme(scheme: ExerciseScheme): List<ProgramStage> {
        fun stagePlanForWeek(week: Int): String = when (scheme) {
            ExerciseScheme.W531_OPPOSE_5X5 -> if (week == 4) {
                "N:60%TM:5;N:60%TM:5;N:60%TM:5"
            } else {
                "W:50%TM:5;W:70%TM:3;" + List(5) { "N:85%TM:5" }.joinToString(";")
            }
            else -> {
                val force5s = scheme == ExerciseScheme.W531_5S_PRO || scheme == ExerciseScheme.W531_5S_PRO_FSL
                val amrap = scheme == ExerciseScheme.W531_AMRAP || scheme == ExerciseScheme.W531_AMRAP_FSL
                val fsl = scheme == ExerciseScheme.W531_AMRAP_FSL || scheme == ExerciseScheme.W531_5S_PRO_FSL
                val bbb = scheme == ExerciseScheme.W531_BBB
                val (pcts, reps) = when (week) {
                    1 -> listOf(65, 75, 85) to listOf(5, 5, 5)
                    2 -> listOf(70, 80, 90) to if (force5s) listOf(5, 5, 5) else listOf(3, 3, 3)
                    3 -> listOf(75, 85, 95) to if (force5s) listOf(5, 5, 5) else listOf(5, 3, 1)
                    else -> listOf(40, 50, 60) to listOf(5, 5, 5)
                }
                val isDeload = week == 4
                val parts = mutableListOf<String>()
                if (!isDeload) {
                    parts += "W:40%TM:5"
                    parts += "W:50%TM:5"
                    parts += "W:60%TM:3"
                }
                pcts.forEachIndexed { idx, pct ->
                    val code = if (amrap && !isDeload && idx == 2) "F" else "N"
                    parts += "$code:$pct%TM:${reps[idx]}"
                }
                if (!isDeload && fsl) {
                    repeat(5) { parts += "N:${pcts.first()}%TM:5" }
                }
                if (!isDeload && bbb) {
                    repeat(5) { parts += "N:50%TM:10" }
                }
                parts.joinToString(";")
            }
        }
        return listOf(1, 2, 3, 4).map { wk ->
            val label = if (wk == 4) "Week 4 · Deload (%TM)" else "Week $wk · %TM"
            val planStr = stagePlanForWeek(wk)
            val decoded = SetPlan.decode(planStr).orEmpty()
            val work = decoded.filter { it.type != SetType.WARMUP }
            ProgramStage(
                label = label,
                targetSets = work.size.coerceAtLeast(3),
                reps = work.lastOrNull()?.reps ?: 5,
                repsMax = work.maxOfOrNull { it.reps ?: 5 } ?: 5,
                lastSetAmrap = work.lastOrNull()?.type == SetType.FAILURE,
                setPlan = planStr,
                advanceTrigger = StageAdvanceTrigger.EACH_SESSION,
            )
        }
    }

    fun nsunsT1SetPlan(exerciseId: String): String {
        val warmups = if (isDeadliftPattern(exerciseId)) {
            "W:40%TM:5;W:55%TM:3;W:65%TM:2"
        } else {
            "W:40%TM:5;W:55%TM:3;W:65%TM:2"
        }
        return "$warmups;N:75%TM:5;N:85%TM:3;F:95%TM:1;N:90%TM:3;N:85%TM:3;N:80%TM:3;N:75%TM:5;N:70%TM:5;F:65%TM:5"
    }

    fun nsunsT2SetPlan(): String =
        "N:50%TM:6;N:60%TM:5;N:70%TM:3;N:70%TM:5;N:70%TM:7;N:70%TM:4;N:70%TM:6;N:70%TM:8"

    data class SubroutineTemplate(val id: String, val label: String, val description: String)

    val SUBROUTINE_TEMPLATES: List<SubroutineTemplate> = listOf(
        SubroutineTemplate("gzcl_t1", "GZCLP T1 (5×3+ → 6×2+ → 10×1+)", "Step down rep scheme on failure, then reset 85%"),
        SubroutineTemplate("gzcl_t2", "GZCLP T2 (3×10 → 3×8 → 3×6)", "Volume step-down on failure, reset above last 3×10"),
        SubroutineTemplate("lp_step_down", "LP Step-Down (5×5 → 3×5 → 3×3)", "Drop set volume after 3 misses at the same weight (-10% transition)"),
        SubroutineTemplate("w531_wave", "5/3/1 4-Week %TM Wave", "Auto-rotate Wk 1 (65/75/85%) → Wk 2 → Wk 3 → Deload + TM bump"),
        SubroutineTemplate("undulating_pct", "Undulating 3-Week %1RM Wave", "Rotate Hypertrophy (72.5%×8) → Strength (80%×5) → Peak (87.5%×3)"),
    )

    /** Applies a named subroutine preset cleanly to [exercise] for the Program Builder. */
    fun applySubroutineTemplate(exercise: PresetExercise, templateId: String): PresetExercise = when (templateId) {
        "gzcl_t1" -> gzclT1Exercise(exercise.exerciseId, exercise.restSeconds).copy(
            notes = exercise.notes,
        )
        "gzcl_t2" -> gzclT2Exercise(exercise.exerciseId, exercise.restSeconds).copy(
            notes = exercise.notes,
        )
        "lp_step_down" -> exercise.copy(
            stages = listOf(
                ProgramStage("5×5", 5, 5, 5, lastSetAmrap = false, advanceTrigger = StageAdvanceTrigger.ON_STALL, stallSessions = 3, nextStageWeightPercent = 90),
                ProgramStage("3×5", 3, 5, 5, lastSetAmrap = false, advanceTrigger = StageAdvanceTrigger.ON_STALL, stallSessions = 3, nextStageWeightPercent = 90),
                ProgramStage("3×3", 3, 3, 3, lastSetAmrap = false, advanceTrigger = StageAdvanceTrigger.ON_STALL, stallSessions = 3),
            ),
            finalStageResetPercent = 85,
            incrementOnPass = true,
            resetAboveLastStage0Pass = false,
            setPlan = null,
        )
        "w531_wave" -> exercise.copy(
            stages = fiveThreeOneStagesForScheme(
                if (exercise.scheme.usesFiveThreeOneCycle) exercise.scheme else ExerciseScheme.W531_AMRAP,
            ),
            setPlan = null,
            useGlobalFiveThreeOneWeek = true,
            incrementOnPass = false,
        )
        "undulating_pct" -> exercise.copy(
            stages = listOf(
                ProgramStage(
                    "Week 1 · Hypertrophy (%1RM)", 4, 8, 8,
                    setPlan = "W:45%1RM:6;W:60%1RM:4;N:72.5%1RM:8;N:72.5%1RM:8;N:72.5%1RM:8;N:72.5%1RM:8",
                    advanceTrigger = StageAdvanceTrigger.EACH_SESSION,
                ),
                ProgramStage(
                    "Week 2 · Strength (%1RM)", 4, 5, 5,
                    setPlan = "W:50%1RM:5;W:65%1RM:3;N:80%1RM:5;N:80%1RM:5;N:80%1RM:5;N:80%1RM:5",
                    advanceTrigger = StageAdvanceTrigger.EACH_SESSION,
                ),
                ProgramStage(
                    "Week 3 · Intensity (%1RM)", 3, 3, 3, lastSetAmrap = true,
                    setPlan = "W:50%1RM:5;W:70%1RM:3;W:80%1RM:1;N:87.5%1RM:3;N:87.5%1RM:3;F:87.5%1RM:3",
                    advanceTrigger = StageAdvanceTrigger.EACH_SESSION,
                ),
            ),
            setPlan = null,
            incrementOnPass = false,
        )
        else -> exercise
    }

    /** Builds an editable Advanced `setPlan` or `stages` snapshot from a simple [PresetExercise]. */
    fun toAdvancedEditable(exercise: PresetExercise): PresetExercise {
        if (exercise.isAdvancedConfigured) return exercise
        return when {
            exercise.scheme == ExerciseScheme.GZCL_T1 -> gzclT1Exercise(exercise.exerciseId, exercise.restSeconds).copy(notes = exercise.notes)
            exercise.scheme == ExerciseScheme.GZCL_T2 -> gzclT2Exercise(exercise.exerciseId, exercise.restSeconds).copy(notes = exercise.notes)
            exercise.scheme.usesFiveThreeOneCycle -> exercise.copy(
                stages = fiveThreeOneStagesForScheme(exercise.scheme),
                useGlobalFiveThreeOneWeek = true,
                incrementOnPass = false,
            )
            exercise.scheme == ExerciseScheme.NSUNS_T1 -> exercise.copy(setPlan = nsunsT1SetPlan(exercise.exerciseId), autoAdjustTmFromAmrap = true)
            exercise.scheme == ExerciseScheme.NSUNS_T2 -> exercise.copy(setPlan = nsunsT2SetPlan())
            exercise.scheme == ExerciseScheme.MADCOW_MON -> exercise.copy(
                setPlan = "N:50%TW:5;N:62.5%TW:5;N:75%TW:5;N:87.5%TW:5;N:TW:5",
            )
            exercise.scheme == ExerciseScheme.MADCOW_FRI -> exercise.copy(
                setPlan = "N:50%TW:5;N:62.5%TW:5;N:75%TW:5;N:87.5%TW:5;N:102.5%TW:3;N:75%TW:8",
            )
            exercise.scheme == ExerciseScheme.GSLP_AMRAP -> {
                val n = exercise.targetSets.coerceIn(1, 10)
                val r = exercise.repsMin.coerceAtLeast(1)
                val plan = (1..n).joinToString(";") { idx ->
                    val t = if (idx == n) "F" else "N"
                    val pct = if (idx == 1) "TW" else "100%TW"
                    "$t:$pct:$r"
                }
                exercise.copy(setPlan = "W:55%TW:4;W:70%TW:3;W:85%TW:2;$plan")
            }
            else -> {
                val n = exercise.targetSets.coerceIn(1, 12)
                val r = exercise.repsMin.coerceAtLeast(1)
                val plan = (1..n).joinToString(";") { "N::$r" }
                exercise.copy(setPlan = plan)
            }
        }
    }

    /** Returns the resolved Training Max (kg) if [scheme] is Training-Max-based, or null otherwise. */
    fun resolvePresetTrainingMaxKg(
        scheme: ExerciseScheme,
        exerciseId: String,
        settings: AppSettings,
        exerciseHistory: List<LoggedLiftSession>,
    ): Double? {
        val active = activeHistory(exerciseHistory, settings)
        val isFresh = settings.programStartedAt > 0L && settings.programStartMode == ProgramStartMode.FRESH_1RM
        val history = active.ifEmpty { if (isFresh) emptyList() else exerciseHistory }
        return when (scheme) {
            ExerciseScheme.W531_AMRAP,
            ExerciseScheme.W531_5S_PRO,
            ExerciseScheme.W531_5S_PRO_FSL,
            ExerciseScheme.W531_AMRAP_FSL,
            ExerciseScheme.W531_BBB,
            ExerciseScheme.W531_OPPOSE_5X5,
            ExerciseScheme.NSUNS_T1 -> resolveTrainingMaxKg(exerciseId, settings, history)
            ExerciseScheme.NSUNS_T2 -> resolveNsunsT2TmKg(exerciseId, settings, history)
            else -> null
        }
    }

    /**
     * Resolves the effective Training Max (kg) for a full [PresetExercise], accounting for custom `%TM` set plans,
     * multi-week `EACH_SESSION` cycle bumps, and AMRAP-based progression (nSuns style).
     */
    fun resolvePresetTrainingMaxKg(
        presetExercise: PresetExercise,
        settings: AppSettings,
        exerciseHistory: List<LoggedLiftSession>,
        currentRoutineId: String? = null,
    ): Double? {
        if (!presetExercise.usesTrainingMax) return null
        val active = activeHistory(exerciseHistory, settings)
        val isFresh = settings.programStartedAt > 0L && settings.programStartMode == ProgramStartMode.FRESH_1RM
        val history = active.ifEmpty { if (isFresh) emptyList() else exerciseHistory }
        var tmKg = if (presetExercise.scheme == ExerciseScheme.NSUNS_T2) {
            resolveNsunsT2TmKg(presetExercise.exerciseId, settings, history)
        } else {
            resolveTrainingMaxKg(presetExercise.exerciseId, settings, history)
        }
        val unit = settings.unit
        val barDisplay = settings.barWeight.takeIf { it > 0.0 } ?: Defaults.bar(unit)
        val plates = settings.plates.ifEmpty { Defaults.plates(unit) }
        fun roundBar(kg: Double): Double = roundToBarStepKg(kg, unit, barDisplay, plates)

        val scoped = scopedHistory(presetExercise.scopeToRoutineDay, currentRoutineId, settings, exerciseHistory)
        if (presetExercise.autoAdjustTmFromAmrap && tmKg > 0.0) {
            tmKg = adjustTmFromAmrapHistory(tmKg, presetExercise.exerciseId, unit, scoped, ::roundBar)
        }
        val stages = presetExercise.stages
        if (stages.isNotEmpty() && stages.first().advanceTrigger == StageAdvanceTrigger.EACH_SESSION && tmKg > 0.0) {
            val startOffset = if (presetExercise.useGlobalFiveThreeOneWeek) (settings.fiveThreeOneWeek - 1).coerceAtLeast(0) else 0
            val cycles = (startOffset + scoped.size) / stages.size
            if (cycles > 0) {
                val perCycleBump = presetExercise.cycleWeightBumpKg
                    ?: gzclIncrementKg(presetExercise.exerciseId, unit, settings.progressionMicroStep)
                if (perCycleBump > 0.0) {
                    tmKg = roundBar(tmKg + perCycleBump * cycles)
                }
            }
        }
        return tmKg.takeIf { it > 0.0 } ?: 0.0
    }

    /**
     * Dynamically generates set seeds for a full [PresetExercise], supporting multi-stage subroutine transitions
     * (on miss, on stall, or rotating waves) as well as custom percentage (`% 1RM`, `% TM`, `% TW`) and weight
     * set plans. Falls back to [ExerciseScheme] generation when in Simple mode.
     */
    fun generateSets(
        presetExercise: PresetExercise,
        equipment: Equipment? = null,
        currentRoutineId: String? = null,
        settings: AppSettings,
        exerciseHistory: List<LoggedLiftSession>,
        previousFallback: List<LoggedSetSnapshot>,
    ): List<SetSeed>? {
        val unit = settings.unit
        val barDisplay = settings.barWeight.takeIf { it > 0.0 } ?: Defaults.bar(unit)
        val plates = settings.plates.ifEmpty { Defaults.plates(unit) }
        fun roundBar(kg: Double): Double = roundToBarStepKg(kg, unit, barDisplay, plates)
        val barKg = unit.toKg(barDisplay)

        if (presetExercise.stages.isNotEmpty()) {
            return generateStagedSets(
                exercise = presetExercise,
                equipment = equipment,
                unit = unit,
                barKg = barKg,
                roundBar = ::roundBar,
                settings = settings,
                history = exerciseHistory,
                previousFallback = previousFallback,
                currentRoutineId = currentRoutineId,
            )
        }

        if (presetExercise.setPlan != null) {
            return generateCustomPlanSets(
                exercise = presetExercise,
                planText = presetExercise.setPlan,
                equipment = equipment,
                unit = unit,
                roundBar = ::roundBar,
                settings = settings,
                history = exerciseHistory,
                previousFallback = previousFallback,
                currentRoutineId = currentRoutineId,
            )
        }

        return generateSets(
            scheme = presetExercise.scheme,
            exerciseId = presetExercise.exerciseId,
            targetSets = presetExercise.targetSets,
            repsMin = presetExercise.repsMin,
            settings = settings,
            exerciseHistory = exerciseHistory,
            previousFallback = previousFallback,
            repsMax = presetExercise.repsMax,
            currentRoutineId = currentRoutineId,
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
        val barKg = unit.toKg(barDisplay)

        val week = settings.fiveThreeOneWeek.coerceIn(1, 4)
        val active = activeHistory(exerciseHistory, settings)
        val isFresh = settings.programStartedAt > 0L && settings.programStartMode == ProgramStartMode.FRESH_1RM
        val tmKg = resolveTrainingMaxKg(exerciseId, settings, active.ifEmpty { if (isFresh) emptyList() else exerciseHistory })

        return when (scheme) {
            ExerciseScheme.W531_AMRAP -> build531Sets(tmKg, week, amrap = true, fsl = false, bbb = false, exerciseId = exerciseId, barKg = barKg, roundBar = ::roundBar)
            ExerciseScheme.W531_5S_PRO -> build531Sets(tmKg, week, amrap = false, fsl = false, bbb = false, exerciseId = exerciseId, barKg = barKg, roundBar = ::roundBar, force5s = true)
            ExerciseScheme.W531_5S_PRO_FSL -> build531Sets(tmKg, week, amrap = false, fsl = true, bbb = false, exerciseId = exerciseId, barKg = barKg, roundBar = ::roundBar, force5s = true)
            ExerciseScheme.W531_AMRAP_FSL -> build531Sets(tmKg, week, amrap = true, fsl = true, bbb = false, exerciseId = exerciseId, barKg = barKg, roundBar = ::roundBar)
            ExerciseScheme.W531_BBB -> build531Sets(tmKg, week, amrap = false, fsl = false, bbb = true, exerciseId = exerciseId, barKg = barKg, roundBar = ::roundBar)
            ExerciseScheme.W531_OPPOSE_5X5 -> build531Oppose5x5(tmKg, week, exerciseId, barKg, ::roundBar)
            ExerciseScheme.NSUNS_T1 -> {
                val scoped = scopedHistory(scopeToRoutineDay = true, currentRoutineId = currentRoutineId, settings = settings, history = exerciseHistory)
                val adjustedTm = adjustTmFromAmrapHistory(tmKg, exerciseId, unit, scoped, ::roundBar)
                buildNsunsT1Sets(adjustedTm, exerciseId, barKg, ::roundBar)
            }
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
                val warmups = barbellRampWarmups(
                    baseWeightKg = target,
                    exerciseId = exerciseId,
                    barKg = barKg,
                    includeEmptyBar = true,
                    rungs = listOf(0.50 to 5, 0.70 to 3, 0.85 to 2),
                    roundBar = ::roundBar,
                )
                warmups + SetSeed(SetType.NORMAL, target, 5)
            }

            ExerciseScheme.TM_MON_VOLUME -> {
                val baseFri = lastTexasFridayWeightKg(active)
                    .takeIf { it > 0.0 }
                    ?: if (settings.programStartedAt == 0L) lastTexasFridayWeightKg(exerciseHistory) else 0.0
                val seedFri = if (baseFri > 0.0) baseFri else seedWorkingWeightKg(exerciseId, 5, settings, exerciseHistory, ::roundBar)
                val volFactor = settings.texasVolumePercent.coerceIn(75, 95) / 100.0
                val target = if (seedFri > 0.0) roundBar(seedFri * volFactor) else 0.0
                val working = List(5) { SetSeed(SetType.NORMAL, target, 5) }
                val warmups = barbellRampWarmups(
                    baseWeightKg = target,
                    exerciseId = exerciseId,
                    barKg = barKg,
                    includeEmptyBar = true,
                    rungs = listOf(0.50 to 5, 0.75 to 3),
                    roundBar = ::roundBar,
                )
                warmups + working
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
                val warmups = barbellRampWarmups(
                    baseWeightKg = target,
                    exerciseId = exerciseId,
                    barKg = barKg,
                    includeEmptyBar = false,
                    rungs = listOf(0.55 to 5),
                    roundBar = ::roundBar,
                )
                warmups + working
            }

            ExerciseScheme.TM_WED_RECOVERY_PRESS ->
                linearProgressionSets(
                    exerciseId = exerciseId,
                    targetSets = 3,
                    targetReps = 5,
                    amrap = false,
                    unit = unit,
                    barKg = barKg,
                    warmupRungs = listOf(0.50 to 5, 0.75 to 3),
                    roundBar = ::roundBar,
                    settings = settings,
                    history = exerciseHistory,
                    currentRoutineId = currentRoutineId,
                )

            ExerciseScheme.LP_3X5 ->
                linearProgressionSets(
                    exerciseId = exerciseId,
                    targetSets = targetSets,
                    targetReps = 5,
                    amrap = false,
                    unit = unit,
                    barKg = barKg,
                    warmupRungs = listOf(0.45 to 5, 0.65 to 3, 0.85 to 2),
                    roundBar = ::roundBar,
                    settings = settings,
                    history = exerciseHistory,
                    currentRoutineId = currentRoutineId,
                )

            ExerciseScheme.LP_5X5 ->
                linearProgressionSets(
                    exerciseId = exerciseId,
                    targetSets = targetSets,
                    targetReps = 5,
                    amrap = false,
                    unit = unit,
                    barKg = barKg,
                    warmupRungs = listOf(0.50 to 5, 0.70 to 3, 0.85 to 1),
                    roundBar = ::roundBar,
                    settings = settings,
                    history = exerciseHistory,
                    currentRoutineId = currentRoutineId,
                )

            ExerciseScheme.GSLP_AMRAP ->
                greyskullSets(exerciseId, targetSets = targetSets, targetReps = 5, unit, barKg, ::roundBar, settings, exerciseHistory, currentRoutineId)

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
                    barKg = barKg,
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
                    barKg = barKg,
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
                doubleProgressionSets(exerciseId, targetSets, repsMin, repsMax, unit, barKg, ::roundBar, settings, exerciseHistory, previousFallback)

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

    private fun isDeadliftPattern(exerciseId: String): Boolean =
        exerciseId == "conventional_deadlift" || exerciseId == "romanian_deadlift"

    /**
     * Builds progressive, plate-rounded warm-up sets from [rungs] (fraction of [baseWeightKg] to reps).
     * Skips empty-bar sets on deadlifts and drops duplicate or over-heavy steps so every warm-up
     * remains strictly lighter than [firstWorkingWeightKg].
     */
    private fun barbellRampWarmups(
        baseWeightKg: Double,
        firstWorkingWeightKg: Double = baseWeightKg,
        exerciseId: String,
        barKg: Double,
        includeEmptyBar: Boolean,
        rungs: List<Pair<Double, Int>>,
        roundBar: (Double) -> Double,
        recordTrainingMaxPercent: Boolean = false,
    ): List<SetSeed> {
        if (baseWeightKg <= 0.0 || firstWorkingWeightKg <= barKg + 0.25) return emptyList()
        val out = ArrayList<SetSeed>(rungs.size + 1)
        var lastAddedKg = 0.0
        if (includeEmptyBar && !isDeadliftPattern(exerciseId) && barKg > 0.0) {
            val roundedBar = roundBar(barKg)
            if (roundedBar < firstWorkingWeightKg - 0.25) {
                out += SetSeed(SetType.WARMUP, roundedBar, 5)
                lastAddedKg = roundedBar
            }
        }
        for ((pct, reps) in rungs) {
            val rounded = roundBar(baseWeightKg * pct)
            if (rounded >= firstWorkingWeightKg - 0.25) continue
            if (rounded <= lastAddedKg + 0.25) continue
            out += SetSeed(SetType.WARMUP, rounded, reps, trainingMaxPercent = if (recordTrainingMaxPercent) pct * 100.0 else null)
            lastAddedKg = rounded
        }
        return out
    }

    private fun build531Sets(
        tmKg: Double,
        week: Int,
        amrap: Boolean,
        fsl: Boolean,
        bbb: Boolean,
        exerciseId: String,
        barKg: Double,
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
            out += barbellRampWarmups(
                baseWeightKg = tmKg,
                firstWorkingWeightKg = w(pctList.first()),
                exerciseId = exerciseId,
                barKg = barKg,
                includeEmptyBar = false,
                rungs = listOf(0.40 to 5, 0.50 to 5, 0.60 to 3),
                roundBar = roundBar,
                recordTrainingMaxPercent = true,
            )
        }
        pctList.forEachIndexed { idx, pct ->
            val type = if (amrap && !isDeload && idx == 2) SetType.FAILURE else SetType.NORMAL
            out += SetSeed(type, w(pct), repList[idx], trainingMaxPercent = pct * 100.0)
        }
        if (!isDeload && fsl) {
            val fslPct = pctList.first()
            val fslWeight = w(fslPct)
            repeat(5) { out += SetSeed(SetType.NORMAL, fslWeight, 5, trainingMaxPercent = fslPct * 100.0) }
        }
        if (!isDeload && bbb) {
            val bbbWeight = w(0.50)
            repeat(5) { out += SetSeed(SetType.NORMAL, bbbWeight, 10, trainingMaxPercent = 50.0) }
        }
        return out
    }

    private fun build531Oppose5x5(
        tmKg: Double,
        week: Int,
        exerciseId: String,
        barKg: Double,
        roundBar: (Double) -> Double,
    ): List<SetSeed> {
        fun w(pct: Double) = if (tmKg > 0.0) roundBar(tmKg * pct) else 0.0
        if (week == 4) return List(3) { SetSeed(SetType.NORMAL, w(0.60), 5, trainingMaxPercent = 60.0) }
        val pct = 0.85
        val target = w(pct)
        val warmups = barbellRampWarmups(
            baseWeightKg = tmKg,
            firstWorkingWeightKg = target,
            exerciseId = exerciseId,
            barKg = barKg,
            includeEmptyBar = false,
            rungs = listOf(0.50 to 5, 0.70 to 3),
            roundBar = roundBar,
            recordTrainingMaxPercent = true,
        )
        return warmups + List(5) { SetSeed(SetType.NORMAL, target, 5, trainingMaxPercent = pct * 100.0) }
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
        barKg: Double,
        warmupRungs: List<Pair<Double, Int>>,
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
        val warmups = barbellRampWarmups(
            baseWeightKg = nextWeight,
            exerciseId = exerciseId,
            barKg = barKg,
            includeEmptyBar = true,
            rungs = warmupRungs,
            roundBar = roundBar,
        )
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
        barKg: Double,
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
        val warmups = barbellRampWarmups(
            baseWeightKg = nextWeight,
            exerciseId = exerciseId,
            barKg = barKg,
            includeEmptyBar = true,
            rungs = listOf(0.55 to 4, 0.70 to 3, 0.85 to 2),
            roundBar = roundBar,
        )
        val working = List(targetSets) { i ->
            SetSeed(if (i == targetSets - 1) SetType.FAILURE else SetType.NORMAL, nextWeight, targetReps)
        }
        return warmups + working
    }

    private fun gzclWarmups(
        workingWeightKg: Double,
        isT2: Boolean,
        exerciseId: String,
        barKg: Double,
        roundBar: (Double) -> Double,
    ): List<SetSeed> = if (isT2) {
        // T2 follows T1 when already warmed up: one transition set at 60%.
        barbellRampWarmups(
            baseWeightKg = workingWeightKg,
            exerciseId = exerciseId,
            barKg = barKg,
            includeEmptyBar = false,
            rungs = listOf(0.60 to 5),
            roundBar = roundBar,
        )
    } else {
        barbellRampWarmups(
            baseWeightKg = workingWeightKg,
            exerciseId = exerciseId,
            barKg = barKg,
            includeEmptyBar = true,
            rungs = listOf(0.50 to 5, 0.70 to 3, 0.85 to 2),
            roundBar = roundBar,
        )
    }

    private fun gzclStagedSets(
        exerciseId: String,
        stages: List<Pair<Int, Int>>,
        amrap: Boolean,
        isT2: Boolean,
        unit: WeightUnit,
        barKg: Double,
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
            val warmups = gzclWarmups(seedWeight, isT2, exerciseId, barKg, roundBar)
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
        val warmups = gzclWarmups(nextWeight, isT2, exerciseId, barKg, roundBar)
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
        exerciseId: String,
        barKg: Double,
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
        val warmups = barbellRampWarmups(
            baseWeightKg = tmKg,
            firstWorkingWeightKg = w(0.75),
            exerciseId = exerciseId,
            barKg = barKg,
            includeEmptyBar = true,
            rungs = listOf(0.40 to 5, 0.55 to 3, 0.65 to 2),
            roundBar = roundBar,
            recordTrainingMaxPercent = true,
        )
        return warmups + scheme.map { (pct, reps, type) -> SetSeed(type, w(pct), reps, trainingMaxPercent = pct * 100.0) }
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
        return scheme.map { (pct, reps) -> SetSeed(SetType.NORMAL, w(pct), reps, trainingMaxPercent = pct * 100.0) }
    }

    private fun doubleProgressionSets(
        exerciseId: String,
        targetSets: Int,
        repsMin: Int,
        repsMax: Int,
        unit: WeightUnit,
        barKg: Double,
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

        val warmups = if (isCoreBarbell) {
            barbellRampWarmups(
                baseWeightKg = nextWeight,
                exerciseId = exerciseId,
                barKg = barKg,
                includeEmptyBar = true,
                rungs = listOf(0.50 to 5, 0.75 to 3),
                roundBar = roundBar,
            )
        } else emptyList()
        return warmups + List(targetSets) { SetSeed(SetType.NORMAL, nextWeight, nextReps) }
    }

    private fun scopedHistory(
        scopeToRoutineDay: Boolean,
        currentRoutineId: String?,
        settings: AppSettings,
        history: List<LoggedLiftSession>,
        isT2Hint: Boolean? = null,
    ): List<LoggedLiftSession> {
        val active = activeHistory(history, settings)
        val exact = currentRoutineId?.let { id ->
            val prefix = id.substringBefore("__") + "__"
            active.filter { s ->
                val matchesRoutine = if (scopeToRoutineDay) {
                    s.routineId == id
                } else {
                    s.routineId?.startsWith(prefix) == true
                }
                matchesRoutine && completedWorkingSets(s).isNotEmpty()
            }
        }.orEmpty()
        return when {
            exact.isNotEmpty() -> exact.sortedBy { it.startedAt }
            settings.programStartedAt == 0L || currentRoutineId == null ->
                active.filter { s ->
                    val work = completedWorkingSets(s)
                    if (work.isEmpty()) return@filter false
                    when (isT2Hint) {
                        true -> work.any { it.reps >= 6 }
                        false -> work.any { it.reps <= 6 }
                        null -> true
                    }
                }.sortedBy { it.startedAt }
            else -> emptyList()
        }
    }

    /**
     * Progresses Training Max automatically for nSuns-style heavy `1+` AMRAP sets:
     * - 0–1 reps twice -> 10% TM reset
     * - 2–3 reps -> +5 lb / 2.5 kg
     * - 4–5 reps -> +10 lb (lower) / +5 lb (upper)
     * - 6+ reps -> +10 lb (upper) / +15 lb (lower)
     */
    private fun adjustTmFromAmrapHistory(
        baseTmKg: Double,
        exerciseId: String,
        unit: WeightUnit,
        sessions: List<LoggedLiftSession>,
        roundBar: (Double) -> Double,
    ): Double {
        if (baseTmKg <= 0.0 || sessions.isEmpty()) return baseTmKg
        var tm = baseTmKg
        var consecutiveLowAmrap = 0
        val baseStep = smallIncrementKg(exerciseId, unit)
        val bigStep = gzclIncrementKg(exerciseId, unit)
        for (s in sessions) {
            val work = completedWorkingSets(s)
            if (work.isEmpty()) continue
            val heavySet = work.maxByOrNull { it.weightKg } ?: continue
            val amrapReps = heavySet.reps
            when {
                amrapReps >= 6 -> {
                    consecutiveLowAmrap = 0
                    tm = roundBar(tm + baseStep + bigStep)
                }
                amrapReps >= 4 -> {
                    consecutiveLowAmrap = 0
                    tm = roundBar(tm + bigStep)
                }
                amrapReps >= 2 -> {
                    consecutiveLowAmrap = 0
                    tm = roundBar(tm + baseStep)
                }
                else -> {
                    consecutiveLowAmrap++
                    if (consecutiveLowAmrap >= 2) {
                        consecutiveLowAmrap = 0
                        tm = roundBar(tm * 0.90)
                    }
                }
            }
        }
        return tm
    }

    private fun stagePassCheck(work: List<LoggedSetSnapshot>, stage: ProgramStage): Boolean {
        val plan = SetPlan.decode(stage.setPlan)?.filter { it.type != SetType.WARMUP }
        if (plan != null && plan.isNotEmpty()) {
            if (work.size < plan.size) return false
            val defaultReps = stage.reps.coerceAtLeast(1)
            return plan.indices.all { i -> work[i].reps >= (plan[i].reps ?: defaultReps) }
        }
        val reqSets = stage.targetSets.coerceAtLeast(1)
        val reqReps = stage.reps.coerceAtLeast(1)
        return work.size >= reqSets && work.all { it.reps >= reqReps }
    }

    private fun stageIncrementKg(
        exercise: PresetExercise,
        unit: WeightUnit,
        settings: AppSettings,
    ): Double = if (exercise.scheme == ExerciseScheme.GZCL_T1 || exercise.scheme == ExerciseScheme.GZCL_T2) {
        gzclIncrementKg(exercise.exerciseId, unit, settings.progressionMicroStep)
    } else {
        smallIncrementKg(exercise.exerciseId, unit, settings.progressionMicroStep)
    }

    private fun resolveBaseOneRmKg(
        exerciseId: String,
        settings: AppSettings,
        fullHistory: List<LoggedLiftSession>,
        activeHistory: List<LoggedLiftSession>,
    ): Double {
        val isFresh = settings.programStartedAt > 0L && settings.programStartMode == ProgramStartMode.FRESH_1RM
        val pool = activeHistory.ifEmpty { if (isFresh) emptyList() else fullHistory }
        return estimateOneRepMaxKg(pool, settings.oneRmFormula)
            ?: settings.programOneRmKg[exerciseId]?.takeIf { it > 0.0 }
            ?: settings.trainingMaxKg[exerciseId]?.takeIf { it > 0.0 }?.div(0.90)
            ?: 0.0
    }

    private fun renderSetPlanSeeds(
        planText: String,
        oneRmKg: Double,
        trainingMaxKg: Double,
        workingWeightKg: Double,
        equipment: Equipment?,
        settings: AppSettings,
    ): List<SetSeed>? {
        val decoded = SetPlan.decode(planText) ?: return null
        val adjusted = if (workingWeightKg > 0.0 && decoded.any { it.isTrainingWeight }) {
            decoded.map { s ->
                if (s.isTrainingWeight && (s.weightKg == null || s.weightKg <= 0.0)) {
                    s.copy(weightKg = workingWeightKg)
                } else s
            }
        } else decoded
        return SetStructure.forRoutine(
            plan = adjusted,
            targetSets = SetPlan.workingSets(adjusted).coerceAtLeast(1),
            previous = emptyList(),
            autoOneRmKg = oneRmKg,
            autoTrainingMaxKg = trainingMaxKg,
            autoWorkingWeightKg = workingWeightKg,
            equipment = equipment,
            settings = settings,
        )
    }

    private fun generateCustomPlanSets(
        exercise: PresetExercise,
        planText: String,
        equipment: Equipment?,
        unit: WeightUnit,
        roundBar: (Double) -> Double,
        settings: AppSettings,
        history: List<LoggedLiftSession>,
        previousFallback: List<LoggedSetSnapshot>,
        currentRoutineId: String?,
    ): List<SetSeed>? {
        val decoded = SetPlan.decode(planText) ?: return null
        val active = activeHistory(history, settings)
        val scoped = scopedHistory(exercise.scopeToRoutineDay, currentRoutineId, settings, history)
        val workPlan = decoded.filter { it.type != SetType.WARMUP }
        val minPlannedReps = workPlan.mapNotNull { it.reps }.minOrNull() ?: exercise.repsMin.coerceAtLeast(1)

        val baseTm = resolvePresetTrainingMaxKg(exercise, settings, history, currentRoutineId) ?: 0.0
        val oneRmKg = resolveBaseOneRmKg(exercise.exerciseId, settings, history, active)

        val usesWorkingAnchor = decoded.any { it.isTrainingWeight || (it.oneRmPercent != null && it.percentBase == PercentBase.WORKING_WEIGHT) }
        val workingKg = if (usesWorkingAnchor) {
            if (scoped.isNotEmpty() && exercise.incrementOnPass) {
                val lastWork = completedWorkingSets(scoped.last())
                val prevWeight = lastWork.maxOfOrNull { it.weightKg } ?: 0.0
                val passed = lastWork.size >= workPlan.size.coerceAtLeast(1) &&
                    workPlan.indices.all { i -> lastWork[i].reps >= (workPlan[i].reps ?: minPlannedReps) }
                val inc = stageIncrementKg(exercise, unit, settings)
                val misses = if (!passed && prevWeight > 0.0) {
                    scoped.asReversed().takeWhile { s ->
                        val w = completedWorkingSets(s)
                        val maxW = w.maxOfOrNull { it.weightKg } ?: 0.0
                        val ok = w.size >= workPlan.size.coerceAtLeast(1) &&
                            workPlan.indices.all { i -> w[i].reps >= (workPlan[i].reps ?: minPlannedReps) }
                        !ok && abs(maxW - prevWeight) < 0.5
                    }.size
                } else 0
                val threshold = settings.lpMissDeloadThreshold
                when {
                    prevWeight <= 0.0 -> seedWorkingWeightKg(exercise.exerciseId, minPlannedReps, settings, history, roundBar)
                    passed -> roundBar(prevWeight + inc)
                    threshold > 0 && misses >= threshold -> roundBar(prevWeight * 0.90)
                    else -> prevWeight
                }
            } else {
                val fallbackKg = previousFallback.filter { it.type != SetType.WARMUP && it.weightKg > 0.0 }
                    .maxOfOrNull { it.weightKg } ?: 0.0
                seedWorkingWeightKg(exercise.exerciseId, minPlannedReps, settings, history, roundBar)
                    .takeIf { it > 0.0 } ?: fallbackKg
            }
        } else 0.0

        return renderSetPlanSeeds(planText, oneRmKg, baseTm, workingKg, equipment, settings)
    }

    private fun generateStagedSets(
        exercise: PresetExercise,
        equipment: Equipment?,
        unit: WeightUnit,
        barKg: Double,
        roundBar: (Double) -> Double,
        settings: AppSettings,
        history: List<LoggedLiftSession>,
        previousFallback: List<LoggedSetSnapshot>,
        currentRoutineId: String?,
    ): List<SetSeed> {
        val stages = exercise.stages
        val isGzclT1 = exercise.scheme == ExerciseScheme.GZCL_T1
        val isGzclT2 = exercise.scheme == ExerciseScheme.GZCL_T2
        val isT2Hint = when {
            isGzclT2 -> true
            isGzclT1 -> false
            else -> null
        }
        val scoped = scopedHistory(exercise.scopeToRoutineDay, currentRoutineId, settings, history, isT2Hint)
        val active = activeHistory(history, settings)
        val firstTrigger = stages.first().advanceTrigger

        // 1. Rotating weekly / per-session waves (EACH_SESSION)
        if (firstTrigger == StageAdvanceTrigger.EACH_SESSION) {
            val startOffset = if (exercise.useGlobalFiveThreeOneWeek) (settings.fiveThreeOneWeek - 1).coerceAtLeast(0) else 0
            val idx = (startOffset + scoped.size) % stages.size
            val stage = stages[idx]
            val tmKg = resolvePresetTrainingMaxKg(exercise, settings, history, currentRoutineId) ?: 0.0
            val oneRmBase = resolveBaseOneRmKg(exercise.exerciseId, settings, history, active)
            val cycles = (startOffset + scoped.size) / stages.size
            val oneRmBump = if (cycles > 0 && !exercise.usesTrainingMax) {
                cycles * (exercise.cycleWeightBumpKg ?: stageIncrementKg(exercise, unit, settings))
            } else 0.0
            val oneRmKg = if (oneRmBase > 0.0) oneRmBase + oneRmBump else 0.0
            val fallbackKg = previousFallback.filter { it.type != SetType.WARMUP && it.weightKg > 0.0 }
                .maxOfOrNull { it.weightKg } ?: 0.0
            val workKg = seedWorkingWeightKg(exercise.exerciseId, stage.reps.coerceAtLeast(1), settings, history, roundBar)
                .takeIf { it > 0.0 } ?: fallbackKg

            val planSeeds = stage.setPlan?.let { planStr ->
                renderSetPlanSeeds(planStr, oneRmKg, tmKg, workKg, equipment, settings)
            }
            if (planSeeds != null) return planSeeds
            return renderSimpleStageSets(exercise.exerciseId, stage, workKg, isGzclT1, isGzclT2, barKg, roundBar)
        }

        // 2. Fail / Stall adaptive subroutine transitions (ON_FAIL, ON_STALL)
        val inc = stageIncrementKg(exercise, unit, settings)
        var stageIdx: Int
        var nextWeight: Double

        if (scoped.isEmpty()) {
            stageIdx = if (settings.programStartMode == ProgramStartMode.FRESH_1RM) {
                0
            } else {
                when {
                    isGzclT1 -> settings.gzclStartT1Stage.coerceIn(0, stages.lastIndex)
                    isGzclT2 -> settings.gzclStartT2Stage.coerceIn(0, stages.lastIndex)
                    else -> 0
                }
            }
            val stage = stages[stageIdx]
            val fallbackKg = previousFallback.filter { it.type != SetType.WARMUP && it.weightKg > 0.0 }
                .maxOfOrNull { it.weightKg } ?: 0.0
            nextWeight = seedWorkingWeightKg(exercise.exerciseId, stage.reps.coerceAtLeast(1), settings, history, roundBar)
                .takeIf { it > 0.0 } ?: fallbackKg
        } else {
            stageIdx = -1
            nextWeight = 0.0
            var lastStage0SuccessWeight = 0.0
            var consecutiveMissesAtStageWeight = 0
            var lastMissWeight = -1.0

            for (session in scoped) {
                val work = completedWorkingSets(session)
                if (work.isEmpty()) continue
                val prevWeight = work.maxOf { it.weightKg }
                if (stageIdx < 0) {
                    stageIdx = if (isGzclT1 || isGzclT2) {
                        inferInitialGzclStage(work, isGzclT2).coerceIn(0, stages.lastIndex)
                    } else 0
                }
                val stage = stages[stageIdx]
                val passed = stagePassCheck(work, stage)
                if (passed) {
                    consecutiveMissesAtStageWeight = 0
                    lastMissWeight = -1.0
                    if (stageIdx == 0) lastStage0SuccessWeight = prevWeight
                    nextWeight = if (exercise.incrementOnPass) roundBar(prevWeight + inc) else prevWeight
                } else {
                    val trigger = stage.advanceTrigger
                    val shouldAdvance = when (trigger) {
                        StageAdvanceTrigger.ON_FAIL, StageAdvanceTrigger.EACH_SESSION -> true
                        StageAdvanceTrigger.ON_STALL -> {
                            consecutiveMissesAtStageWeight = if (lastMissWeight > 0.0 && abs(prevWeight - lastMissWeight) < 0.5) {
                                consecutiveMissesAtStageWeight + 1
                            } else 1
                            lastMissWeight = prevWeight
                            consecutiveMissesAtStageWeight >= stage.stallSessions.coerceAtLeast(1)
                        }
                    }
                    if (!shouldAdvance) {
                        nextWeight = prevWeight
                    } else {
                        consecutiveMissesAtStageWeight = 0
                        lastMissWeight = -1.0
                        if (stageIdx < stages.lastIndex) {
                            val factor = (stage.nextStageWeightPercent ?: 100).coerceIn(50, 120) / 100.0
                            stageIdx += 1
                            nextWeight = if (factor == 1.0) prevWeight else roundBar(prevWeight * factor)
                        } else {
                            stageIdx = 0
                            val resetPct = when {
                                isGzclT1 -> settings.gzclT1ResetPercent.coerceIn(75, 95)
                                else -> exercise.finalStageResetPercent
                            }
                            nextWeight = when {
                                exercise.resetAboveLastStage0Pass -> {
                                    if (lastStage0SuccessWeight > 0.0) roundBar(lastStage0SuccessWeight + inc)
                                    else roundBar(prevWeight * ((resetPct ?: 80) / 100.0))
                                }
                                resetPct != null -> roundBar(prevWeight * (resetPct.coerceIn(50, 100) / 100.0))
                                else -> prevWeight
                            }
                        }
                    }
                }
            }
            if (stageIdx < 0) stageIdx = 0
        }

        val activeStage = stages[stageIdx]
        val planSeeds = activeStage.setPlan?.let { planStr ->
            val tmKg = resolvePresetTrainingMaxKg(exercise, settings, history, currentRoutineId) ?: 0.0
            val oneRmKg = resolveBaseOneRmKg(exercise.exerciseId, settings, history, active)
            renderSetPlanSeeds(planStr, oneRmKg, tmKg, nextWeight, equipment, settings)
        }
        if (planSeeds != null) return planSeeds
        return renderSimpleStageSets(exercise.exerciseId, activeStage, nextWeight, isGzclT1, isGzclT2, barKg, roundBar)
    }

    private fun renderSimpleStageSets(
        exerciseId: String,
        stage: ProgramStage,
        workingWeightKg: Double,
        isGzclT1: Boolean,
        isGzclT2: Boolean,
        barKg: Double,
        roundBar: (Double) -> Double,
    ): List<SetSeed> {
        val warmups = when {
            isGzclT2 -> gzclWarmups(workingWeightKg, isT2 = true, exerciseId, barKg, roundBar)
            isGzclT1 -> gzclWarmups(workingWeightKg, isT2 = false, exerciseId, barKg, roundBar)
            exerciseId in CORE_LIFTS.map { it.first } -> barbellRampWarmups(
                baseWeightKg = workingWeightKg,
                exerciseId = exerciseId,
                barKg = barKg,
                includeEmptyBar = true,
                rungs = listOf(0.50 to 5, 0.70 to 3, 0.85 to 2),
                roundBar = roundBar,
            )
            else -> emptyList()
        }
        val count = stage.targetSets.coerceAtLeast(1)
        val reps = stage.reps.coerceAtLeast(1)
        val working = List(count) { i ->
            SetSeed(if (stage.lastSetAmrap && i == count - 1) SetType.FAILURE else SetType.NORMAL, workingWeightKg, reps)
        }
        return warmups + working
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
