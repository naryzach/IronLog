package com.naryzach.ironlog.data.settings

import com.naryzach.ironlog.data.Equipment
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.domain.OneRmFormula

enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

/** CLEAN: white / near-black with hairline-outlined cards. WARM and NEUTRAL tint the surfaces; PURE is white in light mode and true black (OLED) in dark mode. */
enum class BackgroundStyle(val label: String) { CLEAN("Clean"), WARM("Warm"), NEUTRAL("Neutral"), PURE("Pure") }

/** The four colours the user can change. Stored as ARGB longs. */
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

/** Plate weight to ARGB colour. */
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
    /** The duration / volume / sets tiles stay at the top of the workout while you scroll. */
    val pinWorkoutStats: Boolean = true,
    /** The History tab shows compact cards (first few exercise names) instead of the full summary of every exercise. */
    val historyCompact: Boolean = false,
    /** The tab last used on an exercise's page (0 = Demo, 1 = Muscles, 2 = History); the next exercise opens on it. */
    val exerciseTab: Int = 0,
    /** Whether to show a confirmation dialog when finishing a workout. */
    val confirmFinishWorkout: Boolean = true,
    /** Whether all exercises use the same timeframe for history and stats. */
    val unifiedExerciseTimeframe: Boolean = false,
    /** When true, secondary muscles count as 0.5 sets toward weekly volume landmarks; when false, only direct sets count. */
    val countSecondaryMusclesHalf: Boolean = true,
    /** IDs of preset training programs (Starting Strength, GZCLP, Texas Method, 5/3/1) enabled in Settings. */
    val enabledPrograms: Set<String> = emptySet(),
    /** Training Maxes in kilograms keyed by exerciseId (e.g. Squat, Bench, Deadlift, OHP for 5/3/1). */
    val trainingMaxKg: Map<String, Double> = emptyMap(),
    /** Current 5/3/1 cycle week (1 = 5s, 2 = 3s, 3 = 5/3/1, 4 = Deload). */
    val fiveThreeOneWeek: Int = 1,
    val colors: Map<ColorSlot, Long> = emptyMap(),
    /** Plate colours the user changed, by plate weight in the CURRENT [unit] (ARGB). Plates not listed use the standard colours. */
    val plateColors: PlateColors = emptyMap(),
) {
    fun color(slot: ColorSlot): Long = colors[slot] ?: slot.default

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
