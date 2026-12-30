package com.naryzach.ironlog.data.settings

import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.Muscle
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.domain.OneRmFormula
import com.naryzach.ironlog.domain.PresetProgram
import com.naryzach.ironlog.domain.ProgramInfo
import com.naryzach.ironlog.domain.Programs
import com.naryzach.ironlog.domain.StepSizes
import java.time.DayOfWeek
import java.time.temporal.WeekFields
import java.util.Locale

enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

enum class WeekStartPref(val label: String) { SYSTEM("System"), MONDAY("Monday"), SUNDAY("Sunday") }

enum class VolumeSortOrder(val label: String) { SETS("Sets"), GROUP("Group"), ZONE("Zone") }

enum class ProgramStartMode(val label: String) {
    /** Carry over current strength/TMs/week from recent workouts into the equivalent point of the new program. */
    EQUIVALENT("Continue at equivalent weights"),
    /** Ignore pre-switch stall/stage history and start Week 1 / Stage 1 from your 1RMs. */
    FRESH_1RM("Start fresh from 1RMs"),
}

/** CLEAN: white / near-black with hairline-outlined cards. WARM and NEUTRAL tint the surfaces; PURE is white in light mode and true black (OLED) in dark mode. */
enum class BackgroundStyle(val label: String) { CLEAN("Clean"), WARM("Warm"), NEUTRAL("Neutral"), PURE("Pure") }

/** The four colors the user can change. Stored as ARGB longs. */
enum class ColorSlot(val label: String, val default: Long) {
    ACCENT("Accent", 0xFF2563EB),
    SECONDARY("Secondary", 0xFF475569),
    MUSCLE_PRIMARY("Muscle highlight (main)", 0xFFE5484D),
    MUSCLE_SECONDARY("Muscle highlight (assisting)", 0xFFF5A524),
}

enum class BackupTarget(val label: String) {
    NONE("Not set up"),
    FOLDER("Cloud / device folder"),
    WEBDAV("NAS / WebDAV server")
}

enum class AutoBackup(val label: String) {
    OFF("Off"),
    AFTER_WORKOUT("After every workout"),
    DAILY("Daily"),
    WEEKLY("Weekly")
}

/** Plates (and counts owned) for one unit system. Count is the TOTAL number of plates of that weight. */
typealias PlateInventory = Map<Double, Int>

/** Plate weight to ARGB color. */
typealias PlateColors = Map<Double, Long>

data class AppSettings(
    val unit: WeightUnit = WeightUnit.localeDefault(),
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val defaultRestSeconds: Int = 90,
    val autoStartRest: Boolean = true,
    val keepScreenOn: Boolean = true,
    val oneRmFormula: OneRmFormula = OneRmFormula.EPLEY,
    /** Bar weights in the CURRENT [unit]. */
    val barWeight: Double = 0.0,
    val ezBarWeight: Double = 0.0,
    val trapBarWeight: Double = 0.0,
    val smithBarWeight: Double = 0.0,
    val plateLoadedBarWeight: Double = 0.0,
    val plates: PlateInventory = emptyMap(),
    val dumbbellHandleWeight: Double = 0.0,
    val dumbbellPlates: PlateInventory = emptyMap(),
    /** True if your dumbbells are handles you load with plates; false for fixed hex dumbbells. */
    val dumbbellPlateLoaded: Boolean = false,
    val background: BackgroundStyle = BackgroundStyle.CLEAN,
    /** Log sets one at a time with big controls and an automatic rest countdown, instead of the full table. */
    val focusMode: Boolean = false,
    /** "Previous" comes from the last time you did this same workout (same routine or name) before falling back to the exercise's last time. */
    val previousFromSameWorkout: Boolean = false,
    /** An ongoing notification while a workout is in progress: tap to return, with a "Complete set" button. */
    val workoutNotification: Boolean = true,
    /** The notification counts down the rest timer while one is running. */
    val notificationRest: Boolean = true,
    /** Send a reminder notification if an active workout hasn't been touched for [staleWorkoutMinutes]. */
    val staleWorkoutReminder: Boolean = true,
    /** Minutes of inactivity before reminding that a workout is still running. */
    val staleWorkoutMinutes: Int = 60,
    /** The duration / volume / sets tiles stay at the top of the workout while you scroll. */
    val pinWorkoutStats: Boolean = true,
    /** Pins the Volume / Reps / Sets bar at the top of Focus Mode. */
    val pinFocusStats: Boolean = false,
    /** What the +/- buttons change a weight by in focus mode and on the watch, in the CURRENT [unit]; the first is the one they start on. */
    val weightSteps: List<Double> = StepSizes.defaultWeight(unit),
    /** The same for the seconds of a timed set. */
    val secondSteps: List<Int> = StepSizes.defaultSeconds,
    /** The History tab shows compact cards (first few exercise names) instead of the full summary of every exercise. */
    val historyCompact: Boolean = false,
    /** The tab last used on an exercise's page (0 = Demo, 1 = Muscles, 2 = History); the next exercise opens on it. */
    val exerciseTab: Int = 0,
    /** Whether to show a confirmation dialog when finishing a workout. */
    val confirmFinishWorkout: Boolean = true,
    /** Whether all exercises use the same timeframe for history and stats. */
    val unifiedExerciseTimeframe: Boolean = false,
    /** When true, Stats tracks weekly MEV / MAV / MRV volume landmarks; when false, uses the classic set tracker. */
    val volumeLandmarksEnabled: Boolean = false,
    /** When true, secondary muscles count as 0.5 sets toward weekly volume landmarks; when false, only direct sets count. */
    val countSecondaryMusclesHalf: Boolean = true,
    /** Names of [Muscle] entries excluded from counting as 0.5 secondary sets (even when secondary counting is on). */
    val excludedSecondaryMuscles: Set<String> = emptySet(),
    /** Which day calendar-week stats ("This week") reset on. */
    val weekStart: WeekStartPref = WeekStartPref.SYSTEM,
    /** How muscles are ordered in the Stats muscle volume breakdown. */
    val volumeSortOrder: VolumeSortOrder = VolumeSortOrder.SETS,
    /** ID of the single currently active preset program, or null when no preset program is active. */
    val activeProgramId: String? = null,
    /** Epoch ms when the current preset program run started (0 = no cutoff). */
    val programStartedAt: Long = 0L,
    /** How the active program was initialized when selected or switched. */
    val programStartMode: ProgramStartMode = ProgramStartMode.EQUIVALENT,
    /** Baseline 1RMs in kg saved when starting or switching a program, keyed by core exerciseId. */
    val programOneRmKg: Map<String, Double> = emptyMap(),
    /** Training Maxes in kilograms keyed by exerciseId (e.g. Squat, Bench, Deadlift, OHP for 5/3/1). */
    val trainingMaxKg: Map<String, Double> = emptyMap(),
    /** Current 5/3/1 cycle week (1 = 5s, 2 = 3s, 3 = 5/3/1, 4 = Deload). */
    val fiveThreeOneWeek: Int = 1,
    /** Use half-sized barbell jumps (e.g. +2.5/5 lb or +1.25/2.5 kg) for linear/GZCLP/weekly progressions. */
    val progressionMicroStep: Boolean = false,
    /** Consecutive misses before a 10% deload in Starting Strength / StrongLifts 5x5 (0 = disabled). */
    val lpMissDeloadThreshold: Int = 3,
    /** Percentage of failed 10x1+ weight to reset to in GZCLP T1. */
    val gzclT1ResetPercent: Int = 85,
    /** Initial GZCLP T1 stage when starting/switching with no logged sessions yet (0 = 5x3+, 1 = 6x2+, 2 = 10x1+). */
    val gzclStartT1Stage: Int = 0,
    /** Initial GZCLP T2 stage when starting/switching with no logged sessions yet (0 = 3x10, 1 = 3x8, 2 = 3x6). */
    val gzclStartT2Stage: Int = 0,
    /** Monday 5x5 volume intensity as % of Friday 5RM in Texas Method. */
    val texasVolumePercent: Int = 90,
    /** Double Progression rule: true = all sets must hit repsMax; false = first working set hitting repsMax advances weight. */
    val doubleProgressionStrict: Boolean = true,
    val colors: Map<ColorSlot, Long> = emptyMap(),
    /** Plate colors the user changed, by plate weight in the CURRENT [unit] (ARGB). Plates not listed use the standard colors. */
    val plateColors: PlateColors = emptyMap(),
) {
    val activeProgram: PresetProgram?
        get() = PresetProgram.entries.firstOrNull { it.id == activeProgramId }

    val activeProgramInfo: ProgramInfo?
        get() = Programs.findProgram(activeProgramId)

    fun color(slot: ColorSlot): Long = colors[slot] ?: slot.default

    fun isSecondaryIncluded(muscle: Muscle): Boolean =
        countSecondaryMusclesHalf && muscle.name !in excludedSecondaryMuscles

    fun effectiveFirstDayOfWeek(locale: Locale = Locale.getDefault()): DayOfWeek = when (weekStart) {
        WeekStartPref.SYSTEM -> WeekFields.of(locale).firstDayOfWeek
        WeekStartPref.MONDAY -> DayOfWeek.MONDAY
        WeekStartPref.SUNDAY -> DayOfWeek.SUNDAY
    }

    fun barWeightFor(equipment: Equipment): Double = when (equipment) {
        Equipment.EZ_BAR -> ezBarWeight
        Equipment.TRAP_BAR -> trapBarWeight
        Equipment.SMITH -> smithBarWeight
        Equipment.PLATE_LOADED -> plateLoadedBarWeight
        else -> barWeight
    }

    /** Smallest total-weight jump you can make on a bar with the owned plates (one pair of the smallest plate). */
    fun smallestBarIncrement(): Double = (plates.filter { it.value >= 2 }.keys.minOrNull() ?: 2.5) * 2

    fun smallestDumbbellIncrement(): Double =
        (dumbbellPlates.filter { it.value >= 2 }.keys.minOrNull() ?: unit.defaultDumbbellStep()) * 2
}

fun WeightUnit.defaultDumbbellStep(): Double = if (this == WeightUnit.KG) 1.25 else 2.5

/** Factory defaults, per unit system. */
object Defaults {
    fun bar(unit: WeightUnit) = if (unit == WeightUnit.KG) 20.0 else 45.0
    fun ezBar(unit: WeightUnit) = if (unit == WeightUnit.KG) 10.0 else 20.0
    fun trapBar(unit: WeightUnit) = if (unit == WeightUnit.KG) 25.0 else 55.0
    fun smithBar(unit: WeightUnit) = if (unit == WeightUnit.KG) 15.0 else 35.0
    fun plateLoadedBar(unit: WeightUnit) = 0.0
    fun dumbbellHandle(unit: WeightUnit) = if (unit == WeightUnit.KG) 2.5 else 5.0

    fun plates(unit: WeightUnit): PlateInventory =
        if (unit == WeightUnit.KG) mapOf(25.0 to 4, 20.0 to 8, 15.0 to 4, 10.0 to 8, 5.0 to 6, 2.5 to 6, 1.25 to 4, 0.5 to 2)
        else mapOf(45.0 to 8, 35.0 to 2, 25.0 to 4, 10.0 to 6, 5.0 to 4, 2.5 to 4, 1.25 to 2)

    fun dumbbellPlates(unit: WeightUnit): PlateInventory =
        if (unit == WeightUnit.KG) mapOf(5.0 to 4, 2.5 to 4, 1.25 to 4, 0.5 to 2)
        else mapOf(10.0 to 4, 5.0 to 4, 2.5 to 4, 1.25 to 2)
}

data class BackupSettings(
    val target: BackupTarget = BackupTarget.NONE,
    val folderUri: String = "",
    val folderLabel: String = "",
    val webDavUrl: String = "",
    val webDavUser: String = "",
    /** Sub-folder created on the server to hold the backups. */
    val webDavFolder: String = "IronLog",
    /** SHA-256 of a self-signed server certificate the user explicitly chose to trust ("" = normal validation). */
    val trustedCertSha256: String = "",
    val auto: AutoBackup = AutoBackup.OFF,
    val wifiOnly: Boolean = true,
    val keepLast: Int = 10,
    val lastBackupAt: Long = 0L,
    val lastBackupOk: Boolean = true,
    val lastBackupMessage: String = "",
) {
    val isConfigured: Boolean
        get() = when (target) {
            BackupTarget.NONE -> false
            BackupTarget.FOLDER -> folderUri.isNotBlank()
            BackupTarget.WEBDAV -> webDavUrl.isNotBlank()
        }
}
