package com.naryzach.ironlog.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.naryzach.ironlog.data.Muscle
import com.naryzach.ironlog.data.WeightUnit
import com.naryzach.ironlog.domain.OneRepMax
import com.naryzach.ironlog.domain.OneRmFormula
import com.naryzach.ironlog.domain.StepSizes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private val store get() = context.dataStore

    private object K {
        val unit = stringPreferencesKey("unit")
        val theme = stringPreferencesKey("theme")
        val rest = intPreferencesKey("rest_seconds")
        val autoRest = booleanPreferencesKey("auto_rest")
        val keepOn = booleanPreferencesKey("keep_screen_on")
        val oneRmFormula = stringPreferencesKey("one_rm_formula")
        val seedVersion = intPreferencesKey("seed_version")
        val dbPlateLoaded = booleanPreferencesKey("db_plate_loaded")
        val background = stringPreferencesKey("background_style")
        val focus = booleanPreferencesKey("focus_mode")
        val prevSame = booleanPreferencesKey("previous_same_workout")
        val notif = booleanPreferencesKey("workout_notification")
        val notifRest = booleanPreferencesKey("notification_rest")
        val staleReminder = booleanPreferencesKey("stale_workout_reminder")
        val staleMinutes = intPreferencesKey("stale_workout_minutes")
        val pinStats = booleanPreferencesKey("pin_workout_stats")
        val pinFocusStats = booleanPreferencesKey("pin_focus_stats")
        val historyCompact = booleanPreferencesKey("history_compact")
        val exerciseTab = intPreferencesKey("exercise_tab")
        val confirmFinish = booleanPreferencesKey("confirm_finish_workout")
        val unifiedTimeframe = booleanPreferencesKey("unified_exercise_timeframe")
        val volumeLandmarks = booleanPreferencesKey("volume_landmarks_enabled")
        val countSecondaryHalf = booleanPreferencesKey("count_secondary_muscles_half")
        val excludedSecondary = stringPreferencesKey("excluded_secondary_muscles")
        val weekStart = stringPreferencesKey("week_start_day")
        val volumeSortOrder = stringPreferencesKey("volume_sort_order")
        val enabledPrograms = stringPreferencesKey("enabled_programs")
        val activeProgram = stringPreferencesKey("active_program")
        val programStartedAt = longPreferencesKey("program_started_at")
        val programStartMode = stringPreferencesKey("program_start_mode")
        val programOneRmKg = stringPreferencesKey("program_one_rm_kg")
        val trainingMaxes = stringPreferencesKey("training_max_kg")
        val fiveThreeOneWeek = intPreferencesKey("five_three_one_week")
        val progressionMicroStep = booleanPreferencesKey("prog_micro_step")
        val lpMissDeloadThreshold = intPreferencesKey("lp_miss_deload_threshold")
        val gzclT1ResetPercent = intPreferencesKey("gzcl_t1_reset_pct")
        val gzclStartT1Stage = intPreferencesKey("gzcl_start_t1_stage")
        val gzclStartT2Stage = intPreferencesKey("gzcl_start_t2_stage")
        val texasVolumePercent = intPreferencesKey("texas_volume_pct")
        val doubleProgressionStrict = booleanPreferencesKey("double_prog_strict")
        fun color(slot: ColorSlot) = longPreferencesKey("color_${slot.name.lowercase()}")

        fun weightSteps(u: WeightUnit) = stringPreferencesKey("steps_weight_${u.name}")
        val secondSteps = stringPreferencesKey("steps_seconds")

        fun bar(u: WeightUnit, kind: String) = doublePreferencesKey("bar_${kind}_${u.name}")
        fun plates(u: WeightUnit, kind: String) = stringPreferencesKey("plates_${kind}_${u.name}")
        fun plateColors(u: WeightUnit) = stringPreferencesKey("plate_colors_${u.name}")

        val bTarget = stringPreferencesKey("bk_target")
        val bFolderUri = stringPreferencesKey("bk_folder_uri")
        val bFolderLabel = stringPreferencesKey("bk_folder_label")
        val bUrl = stringPreferencesKey("bk_webdav_url")
        val bUser = stringPreferencesKey("bk_webdav_user")
        val bFolder = stringPreferencesKey("bk_webdav_folder")
        val bCert = stringPreferencesKey("bk_cert_sha256")
        val bAuto = stringPreferencesKey("bk_auto")
        val bWifi = booleanPreferencesKey("bk_wifi_only")
        val bKeep = intPreferencesKey("bk_keep_last")
        val bLastAt = longPreferencesKey("bk_last_at")
        val bLastOk = booleanPreferencesKey("bk_last_ok")
        val bLastMsg = stringPreferencesKey("bk_last_msg")
    }

    val settings: Flow<AppSettings> = store.data.map { it.toSettings() }
    val backup: Flow<BackupSettings> = store.data.map { it.toBackup() }

    suspend fun current(): AppSettings = settings.first()
    suspend fun currentBackup(): BackupSettings = backup.first()

    private fun Preferences.toSettings(): AppSettings {
        val unit = this[K.unit]?.let { n -> WeightUnit.entries.firstOrNull { it.name == n } } ?: WeightUnit.localeDefault()
        val formula = this[K.oneRmFormula]?.let { n -> OneRmFormula.entries.firstOrNull { it.name == n } } ?: OneRmFormula.EPLEY
        OneRepMax.defaultFormula = formula
        return AppSettings(
            unit = unit,
            theme = this[K.theme]?.let { n -> ThemeMode.entries.firstOrNull { it.name == n } } ?: ThemeMode.SYSTEM,
            defaultRestSeconds = this[K.rest] ?: 90,
            autoStartRest = this[K.autoRest] ?: true,
            keepScreenOn = this[K.keepOn] ?: true,
            oneRmFormula = formula,
            barWeight = this[K.bar(unit, "bar")] ?: Defaults.bar(unit),
            ezBarWeight = this[K.bar(unit, "ez")] ?: Defaults.ezBar(unit),
            trapBarWeight = this[K.bar(unit, "trap")] ?: Defaults.trapBar(unit),
            smithBarWeight = this[K.bar(unit, "smith")] ?: Defaults.smithBar(unit),
            plateLoadedBarWeight = this[K.bar(unit, "plateloaded")] ?: Defaults.plateLoadedBar(unit),
            plates = this[K.plates(unit, "bar")]?.let(::decodePlates) ?: Defaults.plates(unit),
            dumbbellHandleWeight = this[K.bar(unit, "dbhandle")] ?: Defaults.dumbbellHandle(unit),
            dumbbellPlates = this[K.plates(unit, "db")]?.let(::decodePlates) ?: Defaults.dumbbellPlates(unit),
            dumbbellPlateLoaded = this[K.dbPlateLoaded] ?: false,
            focusMode = this[K.focus] ?: false,
            previousFromSameWorkout = this[K.prevSame] ?: false,
            workoutNotification = this[K.notif] ?: true,
            notificationRest = this[K.notifRest] ?: true,
            staleWorkoutReminder = this[K.staleReminder] ?: true,
            staleWorkoutMinutes = (this[K.staleMinutes] ?: 60).coerceIn(15, 240),
            pinWorkoutStats = this[K.pinStats] ?: true,
            pinFocusStats = this[K.pinFocusStats] ?: false,
            weightSteps = this[K.weightSteps(unit)]?.let(StepSizes::decodeWeight)?.takeIf { it.isNotEmpty() } ?: StepSizes.defaultWeight(unit),
            secondSteps = this[K.secondSteps]?.let(StepSizes::decodeSeconds)?.takeIf { it.isNotEmpty() } ?: StepSizes.defaultSeconds,
            historyCompact = this[K.historyCompact] ?: false,
            exerciseTab = (this[K.exerciseTab] ?: 0).coerceIn(0, 2),
            confirmFinishWorkout = this[K.confirmFinish] ?: true,
            unifiedExerciseTimeframe = this[K.unifiedTimeframe] ?: false,
            volumeLandmarksEnabled = this[K.volumeLandmarks] ?: false,
            countSecondaryMusclesHalf = this[K.countSecondaryHalf] ?: true,
            excludedSecondaryMuscles = this[K.excludedSecondary]?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
            weekStart = this[K.weekStart]?.let { n -> WeekStartPref.entries.firstOrNull { it.name == n } } ?: WeekStartPref.SYSTEM,
            volumeSortOrder = this[K.volumeSortOrder]?.let { n -> VolumeSortOrder.entries.firstOrNull { it.name == n } } ?: VolumeSortOrder.SETS,
            activeProgramId = this[K.activeProgram]?.ifBlank { null }
                ?: if (K.activeProgram !in this) this[K.enabledPrograms]?.split(',')?.firstOrNull { it.isNotBlank() } else null,
            programStartedAt = this[K.programStartedAt] ?: 0L,
            programStartMode = this[K.programStartMode]?.let { n -> ProgramStartMode.entries.firstOrNull { it.name == n } }
                ?: ProgramStartMode.EQUIVALENT,
            programOneRmKg = this[K.programOneRmKg]?.let(::decodeTrainingMaxes) ?: emptyMap(),
            trainingMaxKg = this[K.trainingMaxes]?.let(::decodeTrainingMaxes) ?: emptyMap(),
            fiveThreeOneWeek = (this[K.fiveThreeOneWeek] ?: 1).coerceIn(1, 4),
            progressionMicroStep = this[K.progressionMicroStep] ?: false,
            lpMissDeloadThreshold = (this[K.lpMissDeloadThreshold] ?: 3).coerceIn(0, 5),
            gzclT1ResetPercent = (this[K.gzclT1ResetPercent] ?: 85).coerceIn(75, 95),
            gzclStartT1Stage = (this[K.gzclStartT1Stage] ?: 0).coerceIn(0, 2),
            gzclStartT2Stage = (this[K.gzclStartT2Stage] ?: 0).coerceIn(0, 2),
            texasVolumePercent = (this[K.texasVolumePercent] ?: 90).coerceIn(75, 95),
            doubleProgressionStrict = this[K.doubleProgressionStrict] ?: true,
            background = this[K.background]?.let { n -> BackgroundStyle.entries.firstOrNull { it.name == n } } ?: BackgroundStyle.CLEAN,
            colors = ColorSlot.entries.mapNotNull { slot -> this[K.color(slot)]?.let { slot to it } }.toMap(),
            plateColors = this[K.plateColors(unit)]?.let(::decodePlateColors) ?: emptyMap(),
        )
    }

    private fun Preferences.toBackup() = BackupSettings(
        target = this[K.bTarget]?.let { n -> BackupTarget.entries.firstOrNull { it.name == n } } ?: BackupTarget.NONE,
        folderUri = this[K.bFolderUri] ?: "",
        folderLabel = this[K.bFolderLabel] ?: "",
        webDavUrl = this[K.bUrl] ?: "",
        webDavUser = this[K.bUser] ?: "",
        webDavFolder = this[K.bFolder] ?: "IronLog",
        trustedCertSha256 = this[K.bCert] ?: "",
        auto = this[K.bAuto]?.let { n -> AutoBackup.entries.firstOrNull { it.name == n } } ?: AutoBackup.OFF,
        wifiOnly = this[K.bWifi] ?: true,
        keepLast = this[K.bKeep] ?: 10,
        lastBackupAt = this[K.bLastAt] ?: 0L,
        lastBackupOk = this[K.bLastOk] ?: true,
        lastBackupMessage = this[K.bLastMsg] ?: "",
    )

    // ---- general -----------------------------------------------------------------------------

    suspend fun setUnit(unit: WeightUnit) = store.edit { it[K.unit] = unit.name }
    suspend fun setTheme(mode: ThemeMode) = store.edit { it[K.theme] = mode.name }
    suspend fun setRestSeconds(seconds: Int) = store.edit { it[K.rest] = seconds.coerceIn(10, 600) }
    suspend fun setAutoStartRest(enabled: Boolean) = store.edit { it[K.autoRest] = enabled }
    suspend fun setKeepScreenOn(enabled: Boolean) = store.edit { it[K.keepOn] = enabled }
    suspend fun setOneRmFormula(formula: OneRmFormula) {
        OneRepMax.defaultFormula = formula
        store.edit { it[K.oneRmFormula] = formula.name }
    }
    suspend fun setDumbbellPlateLoaded(enabled: Boolean) = store.edit { it[K.dbPlateLoaded] = enabled }
    suspend fun setFocusMode(on: Boolean) = store.edit { it[K.focus] = on }
    suspend fun setPreviousFromSameWorkout(on: Boolean) = store.edit { it[K.prevSame] = on }
    suspend fun setWorkoutNotification(on: Boolean) = store.edit { it[K.notif] = on }
    suspend fun setNotificationRest(on: Boolean) = store.edit { it[K.notifRest] = on }
    suspend fun setStaleWorkoutReminder(on: Boolean) = store.edit { it[K.staleReminder] = on }
    suspend fun setStaleWorkoutMinutes(minutes: Int) = store.edit { it[K.staleMinutes] = minutes.coerceIn(15, 240) }
    suspend fun setPinWorkoutStats(on: Boolean) = store.edit { it[K.pinStats] = on }
    suspend fun setPinFocusStats(on: Boolean) = store.edit { it[K.pinFocusStats] = on }
    /** The +/- sizes for [unit]'s weights, first one first; [steps] is cleaned up (see [StepSizes.cleanWeight]). */
    suspend fun setWeightSteps(unit: WeightUnit, steps: List<Double?>) =
        store.edit { it[K.weightSteps(unit)] = StepSizes.encodeWeight(StepSizes.cleanWeight(steps, unit)) }
    suspend fun setSecondSteps(steps: List<Int?>) =
        store.edit { it[K.secondSteps] = StepSizes.encodeSeconds(StepSizes.cleanSeconds(steps)) }
    suspend fun setHistoryCompact(on: Boolean) = store.edit { it[K.historyCompact] = on }
    suspend fun setExerciseTab(tab: Int) = store.edit { it[K.exerciseTab] = tab.coerceIn(0, 2) }
    suspend fun setConfirmFinishWorkout(on: Boolean) = store.edit { it[K.confirmFinish] = on }
    suspend fun setUnifiedExerciseTimeframe(on: Boolean) = store.edit { it[K.unifiedTimeframe] = on }
    suspend fun setVolumeLandmarksEnabled(on: Boolean) = store.edit { it[K.volumeLandmarks] = on }
    suspend fun setCountSecondaryMusclesHalf(on: Boolean) = store.edit { it[K.countSecondaryHalf] = on }
    suspend fun setMuscleSecondaryIncluded(muscle: Muscle, included: Boolean) = store.edit { prefs ->
        val excluded = prefs[K.excludedSecondary]?.split(',')?.filter { it.isNotBlank() }?.toMutableSet() ?: mutableSetOf()
        if (included) excluded.remove(muscle.name) else excluded.add(muscle.name)
        prefs[K.excludedSecondary] = excluded.sorted().joinToString(",")
    }
    suspend fun setWeekStart(pref: WeekStartPref) = store.edit { it[K.weekStart] = pref.name }
    suspend fun setVolumeSortOrder(order: VolumeSortOrder) = store.edit { it[K.volumeSortOrder] = order.name }
    suspend fun switchProgram(
        programId: String?,
        startedAt: Long = System.currentTimeMillis(),
        startMode: ProgramStartMode = ProgramStartMode.EQUIVALENT,
        oneRmKg: Map<String, Double> = emptyMap(),
        trainingMaxKg: Map<String, Double>? = null,
        fiveThreeOneWeek: Int? = null,
        gzclStartT1Stage: Int? = null,
        gzclStartT2Stage: Int? = null,
    ) = store.edit { prefs ->
        prefs[K.activeProgram] = programId.orEmpty()
        prefs.remove(K.enabledPrograms)
        prefs[K.programStartedAt] = if (programId == null) 0L else startedAt
        prefs[K.programStartMode] = startMode.name
        prefs[K.programOneRmKg] = encodeTrainingMaxes(oneRmKg.filterValues { it > 0.0 })
        if (trainingMaxKg != null) {
            prefs[K.trainingMaxes] = encodeTrainingMaxes(trainingMaxKg.filterValues { it > 0.0 })
        }
        if (fiveThreeOneWeek != null) {
            prefs[K.fiveThreeOneWeek] = fiveThreeOneWeek.coerceIn(1, 4)
        }
        if (gzclStartT1Stage != null) {
            prefs[K.gzclStartT1Stage] = gzclStartT1Stage.coerceIn(0, 2)
        }
        if (gzclStartT2Stage != null) {
            prefs[K.gzclStartT2Stage] = gzclStartT2Stage.coerceIn(0, 2)
        }
    }
    suspend fun setTrainingMaxKg(exerciseId: String, kg: Double) = store.edit { prefs ->
        val current = prefs[K.trainingMaxes]?.let(::decodeTrainingMaxes).orEmpty().toMutableMap()
        if (kg > 0.0) current[exerciseId] = kg else current.remove(exerciseId)
        prefs[K.trainingMaxes] = encodeTrainingMaxes(current)
    }
    suspend fun setProgramOneRmKg(exerciseId: String, kg: Double) = store.edit { prefs ->
        val current = prefs[K.programOneRmKg]?.let(::decodeTrainingMaxes).orEmpty().toMutableMap()
        if (kg > 0.0) current[exerciseId] = kg else current.remove(exerciseId)
        prefs[K.programOneRmKg] = encodeTrainingMaxes(current)
    }
    suspend fun setAllTrainingMaxesKg(maxes: Map<String, Double>) = store.edit {
        it[K.trainingMaxes] = encodeTrainingMaxes(maxes.filterValues { v -> v > 0.0 })
    }
    suspend fun setFiveThreeOneWeek(week: Int) = store.edit { it[K.fiveThreeOneWeek] = week.coerceIn(1, 4) }
    suspend fun setProgressionMicroStep(micro: Boolean) = store.edit { it[K.progressionMicroStep] = micro }
    suspend fun setLpMissDeloadThreshold(misses: Int) = store.edit { it[K.lpMissDeloadThreshold] = misses.coerceIn(0, 5) }
    suspend fun setGzclT1ResetPercent(pct: Int) = store.edit { it[K.gzclT1ResetPercent] = pct.coerceIn(75, 95) }
    suspend fun setTexasVolumePercent(pct: Int) = store.edit { it[K.texasVolumePercent] = pct.coerceIn(75, 95) }
    suspend fun setDoubleProgressionStrict(strict: Boolean) = store.edit { it[K.doubleProgressionStrict] = strict }
    suspend fun setBackground(style: BackgroundStyle) = store.edit { it[K.background] = style.name }
    suspend fun setColor(slot: ColorSlot, argb: Long) = store.edit { it[K.color(slot)] = argb }
    suspend fun resetColors() = store.edit { prefs -> ColorSlot.entries.forEach { prefs.remove(K.color(it)) } }

    suspend fun seededVersion(): Int = store.data.first()[K.seedVersion] ?: 0
    suspend fun setSeededVersion(v: Int) = store.edit { it[K.seedVersion] = v }

    // ---- equipment ---------------------------------------------------------------------------

    suspend fun setBarWeights(
        unit: WeightUnit,
        bar: Double,
        ez: Double,
        trap: Double,
        smith: Double,
        dbHandle: Double,
        plateLoaded: Double = Defaults.plateLoadedBar(unit),
    ) =
        store.edit {
            it[K.bar(unit, "bar")] = bar
            it[K.bar(unit, "ez")] = ez
            it[K.bar(unit, "trap")] = trap
            it[K.bar(unit, "smith")] = smith
            it[K.bar(unit, "dbhandle")] = dbHandle
            it[K.bar(unit, "plateloaded")] = plateLoaded
        }

    suspend fun setPlates(unit: WeightUnit, plates: PlateInventory) =
        store.edit { it[K.plates(unit, "bar")] = encodePlates(plates) }

    suspend fun setDumbbellPlates(unit: WeightUnit, plates: PlateInventory) =
        store.edit { it[K.plates(unit, "db")] = encodePlates(plates) }

    /** Color for one plate weight (kg and lb are kept apart). `argb = null` goes back to the standard color. */
    suspend fun setPlateColor(unit: WeightUnit, weight: Double, argb: Long?) = store.edit { prefs ->
        val next = (prefs[K.plateColors(unit)]?.let(::decodePlateColors) ?: emptyMap()).filterKeys { it != weight }
        val updated = if (argb == null) next else next + (weight to argb)
        if (updated.isEmpty()) prefs.remove(K.plateColors(unit)) else prefs[K.plateColors(unit)] = encodePlateColors(updated)
    }

    suspend fun resetPlateColors(unit: WeightUnit) = store.edit { it.remove(K.plateColors(unit)) }

    // ---- portable snapshot (used by export / restore) -----------------------------------------

    /** Every user preference except backup-destination config and internal bookkeeping, as typed strings. */
    suspend fun snapshot(): Map<String, String> =
        store.data.first().asMap().entries
            .filter { !it.key.name.startsWith("bk_") && it.key.name != K.seedVersion.name }
            .mapNotNull { (key, value) ->
                val typed = when (value) {
                    is String -> "s:$value"
                    is Int -> "i:$value"
                    is Boolean -> "b:$value"
                    is Double -> "d:$value"
                    is Long -> "l:$value"
                    else -> return@mapNotNull null
                }
                key.name to typed
            }.toMap()

    suspend fun restoreSnapshot(snapshot: Map<String, String>) {
        store.edit { prefs ->
            for ((name, typed) in snapshot) {
                if (name.startsWith("bk_") || name == K.seedVersion.name || typed.length < 2) continue
                val body = typed.substring(2)
                when (typed[0]) {
                    's' -> prefs[stringPreferencesKey(name)] = body
                    'i' -> body.toIntOrNull()?.let { prefs[intPreferencesKey(name)] = it }
                    'b' -> prefs[booleanPreferencesKey(name)] = body.toBoolean()
                    'd' -> body.toDoubleOrNull()?.let { prefs[doublePreferencesKey(name)] = it }
                    'l' -> body.toLongOrNull()?.let { prefs[longPreferencesKey(name)] = it }
                }
            }
        }
    }

    // ---- backup ------------------------------------------------------------------------------

    suspend fun updateBackup(transform: (BackupSettings) -> BackupSettings) {
        store.edit { prefs ->
            val b = transform(prefs.toBackup())
            prefs[K.bTarget] = b.target.name
            prefs[K.bFolderUri] = b.folderUri
            prefs[K.bFolderLabel] = b.folderLabel
            prefs[K.bUrl] = b.webDavUrl
            prefs[K.bUser] = b.webDavUser
            prefs[K.bFolder] = b.webDavFolder
            prefs[K.bCert] = b.trustedCertSha256
            prefs[K.bAuto] = b.auto.name
            prefs[K.bWifi] = b.wifiOnly
            prefs[K.bKeep] = b.keepLast.coerceIn(1, 365)
            prefs[K.bLastAt] = b.lastBackupAt
            prefs[K.bLastOk] = b.lastBackupOk
            prefs[K.bLastMsg] = b.lastBackupMessage
        }
    }

    companion object {
        fun encodePlates(plates: PlateInventory): String =
            plates.entries.filter { it.value > 0 }.sortedByDescending { it.key }.joinToString(";") { "${it.key}:${it.value}" }

        fun encodePlateColors(colors: PlateColors): String =
            colors.entries.sortedByDescending { it.key }.joinToString(";") { "${it.key}:${it.value}" }

        fun decodePlateColors(text: String): PlateColors =
            text.split(';').mapNotNull { part ->
                val bits = part.split(':')
                val w = bits.getOrNull(0)?.toDoubleOrNull()
                val argb = bits.getOrNull(1)?.toLongOrNull()
                if (w != null && argb != null && w > 0) w to argb else null
            }.toMap()

        fun decodePlates(text: String): PlateInventory =
            text.split(';').mapNotNull { part ->
                val bits = part.split(':')
                val w = bits.getOrNull(0)?.toDoubleOrNull()
                val c = bits.getOrNull(1)?.toIntOrNull()
                if (w != null && c != null && w > 0 && c > 0) w to c else null
            }.toMap()

        fun encodeTrainingMaxes(maxes: Map<String, Double>): String =
            maxes.entries.sortedBy { it.key }.joinToString(";") { "${it.key}:${it.value}" }

        fun decodeTrainingMaxes(text: String): Map<String, Double> =
            text.split(';').mapNotNull { part ->
                val bits = part.split(':')
                val id = bits.getOrNull(0)?.trim().orEmpty()
                val kg = bits.getOrNull(1)?.toDoubleOrNull()
                if (id.isNotEmpty() && kg != null && kg > 0.0) id to kg else null
            }.toMap()
    }
}
