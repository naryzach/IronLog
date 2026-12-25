import Foundation

public enum ImportMode: String, CaseIterable, Sendable {
    case merge = "Merge"
    case replace = "Replace"
}

public struct ImportReport: Equatable, Sendable {
    public var workouts: Int = 0
    public var sets: Int = 0
    public var exercisesCreated: Int = 0
    public var routines: Int = 0
    public var programs: Int = 0

    public var summary: String {
        var parts: [String] = []
        if workouts > 0 { parts.append(WeightFormatter.count(workouts, "workout")) }
        if sets > 0 { parts.append(WeightFormatter.count(sets, "set")) }
        if routines > 0 { parts.append(WeightFormatter.count(routines, "routine")) }
        if programs > 0 { parts.append(WeightFormatter.count(programs, "program")) }
        if exercisesCreated > 0 { parts.append("\(exercisesCreated) new exercise\(exercisesCreated == 1 ? "" : "s")") }
        return parts.isEmpty ? "Imported successfully." : "Imported " + parts.joined(separator: ", ") + "."
    }
}

public struct IronLogPayload: Codable, Sendable {
    public var schemaVersion: Int
    public var hasSeeded: Bool
    public var exercises: [Exercise]
    public var workouts: [Workout]
    public var routines: [Routine]
    public var programs: [ProgramEntity]
    public var settings: AppSettings

    // Legacy fields kept readable for smooth migration from earlier iOS saves
    public var weightUnit: WeightUnit?
    public var defaultFormula: OneRmFormula?
    public var barbellWeight: Double?
    public var plateInventory: [Double: Int]?

    public init(
        schemaVersion: Int = 2,
        hasSeeded: Bool = true,
        exercises: [Exercise] = [],
        workouts: [Workout] = [],
        routines: [Routine] = [],
        programs: [ProgramEntity] = [],
        settings: AppSettings = AppSettings()
    ) {
        self.schemaVersion = schemaVersion
        self.hasSeeded = hasSeeded
        self.exercises = exercises
        self.workouts = workouts
        self.routines = routines
        self.programs = programs
        self.settings = settings
    }

    enum CodingKeys: String, CodingKey {
        case schemaVersion, hasSeeded, exercises, workouts, routines, programs, settings
        case weightUnit, defaultFormula, barbellWeight, plateInventory
    }

    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        schemaVersion = try c.decodeIfPresent(Int.self, forKey: .schemaVersion) ?? 1
        hasSeeded = try c.decodeIfPresent(Bool.self, forKey: .hasSeeded) ?? true
        exercises = try c.decodeIfPresent([Exercise].self, forKey: .exercises) ?? []
        workouts = try c.decodeIfPresent([Workout].self, forKey: .workouts) ?? []
        routines = try c.decodeIfPresent([Routine].self, forKey: .routines) ?? []
        programs = try c.decodeIfPresent([ProgramEntity].self, forKey: .programs) ?? []
        if let s = try c.decodeIfPresent(AppSettings.self, forKey: .settings) {
            settings = s
        } else {
            let unit = try c.decodeIfPresent(WeightUnit.self, forKey: .weightUnit) ?? .lb
            let formula = try c.decodeIfPresent(OneRmFormula.self, forKey: .defaultFormula) ?? .epley
            let bar = try c.decodeIfPresent(Double.self, forKey: .barbellWeight)
            let plates = try c.decodeIfPresent([Double: Int].self, forKey: .plateInventory)
            settings = AppSettings(unit: unit, oneRmFormula: formula, barWeight: bar, plates: plates)
        }
        weightUnit = nil
        defaultFormula = nil
        barbellWeight = nil
        plateInventory = nil
    }
}

public struct TemplatesExportPayload: Codable, Sendable {
    public var unit: WeightUnit
    public var routines: [Routine]
    public var programs: [ProgramEntity]

    public init(unit: WeightUnit, routines: [Routine], programs: [ProgramEntity]) {
        self.unit = unit
        self.routines = routines
        self.programs = programs
    }
}

public final class IronLogRepository: @unchecked Sendable {
    public let baseDirectory: URL
    private let dbFile: URL
    private let lock = NSLock()

    public private(set) var hasSeeded: Bool = false
    public private(set) var exercises: [Exercise] = []
    public private(set) var workouts: [Workout] = []
    public private(set) var routines: [Routine] = []
    public private(set) var programs: [ProgramEntity] = []
    public private(set) var settings: AppSettings = AppSettings()

    // Legacy convenience properties
    public var weightUnit: WeightUnit { settings.unit }
    public var defaultFormula: OneRmFormula { settings.oneRmFormula }
    public var barbellWeight: Double { settings.barWeight }
    public var plateInventory: [Double: Int] { settings.plates }

    public init(baseDirectory: URL) {
        self.baseDirectory = baseDirectory
        self.dbFile = baseDirectory.appendingPathComponent("iron_log.json")
        try? FileManager.default.createDirectory(at: baseDirectory, withIntermediateDirectories: true)
        load()
    }

    public static func defaultLocation() -> URL {
        let docs = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask).first!
        return docs.appendingPathComponent("IronLog", isDirectory: true)
    }

    public func load() {
        lock.lock()
        defer { lock.unlock() }

        guard let data = try? Data(contentsOf: dbFile) else {
            // First launch only: seed built-in exercise catalog & starter routines.
            // Never seed fake demo workouts on subsequent launches or when empty!
            self.exercises = ExerciseSeed.defaultExercises()
            self.routines = ExerciseSeed.defaultRoutines()
            self.workouts = []
            self.programs = []
            self.settings = AppSettings()
            self.hasSeeded = true
            saveLocked()
            return
        }

        let decoder = JSONDecoder()
        if let payload = try? decoder.decode(IronLogPayload.self, from: data) {
            self.hasSeeded = payload.hasSeeded
            self.workouts = payload.workouts
            self.routines = payload.routines
            self.programs = payload.programs
            self.settings = payload.settings

            // Merge any missing built-in exercises (e.g. upgrading from smaller seed to full curated + library)
            let existingById = Dictionary(uniqueKeysWithValues: payload.exercises.map { ($0.id, $0) })
            var merged = payload.exercises
            for builtIn in ExerciseSeed.defaultExercises() {
                if existingById[builtIn.id] == nil {
                    merged.append(builtIn)
                }
            }
            self.exercises = merged
            if merged.count != payload.exercises.count || payload.schemaVersion < 2 {
                saveLocked()
            }
        }
    }

    public func save() {
        lock.lock()
        defer { lock.unlock() }
        saveLocked()
    }

    private func saveLocked() {
        let payload = IronLogPayload(
            schemaVersion: 2,
            hasSeeded: true,
            exercises: exercises,
            workouts: workouts,
            routines: routines,
            programs: programs,
            settings: settings
        )
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        if let data = try? encoder.encode(payload) {
            try? data.write(to: dbFile, options: .atomic)
        }
    }

    // MARK: - Exercises

    public func addExercise(_ exercise: Exercise) {
        lock.lock()
        defer { lock.unlock() }
        exercises.append(exercise)
        saveLocked()
    }

    public func updateExercise(_ exercise: Exercise) {
        lock.lock()
        defer { lock.unlock() }
        if let idx = exercises.firstIndex(where: { $0.id == exercise.id }) {
            exercises[idx] = exercise
            saveLocked()
        }
    }

    public func toggleFavorite(exerciseId: String) {
        lock.lock()
        defer { lock.unlock() }
        if let idx = exercises.firstIndex(where: { $0.id == exerciseId }) {
            exercises[idx].isFavorite.toggle()
            saveLocked()
        }
    }

    public func toggleArchived(exerciseId: String) {
        lock.lock()
        defer { lock.unlock() }
        if let idx = exercises.firstIndex(where: { $0.id == exerciseId }) {
            exercises[idx].isArchived.toggle()
            saveLocked()
        }
    }

    public func deleteExercise(id: String) {
        lock.lock()
        defer { lock.unlock() }
        exercises.removeAll { $0.id == id && !$0.isBuiltIn }
        saveLocked()
    }

    // MARK: - Workouts

    public func saveWorkout(_ workout: Workout) {
        lock.lock()
        defer { lock.unlock() }
        if let idx = workouts.firstIndex(where: { $0.id == workout.id }) {
            workouts[idx] = workout
        } else {
            workouts.append(workout)
        }
        saveLocked()
    }

    public func deleteWorkout(id: String) {
        lock.lock()
        defer { lock.unlock() }
        workouts.removeAll { $0.id == id }
        saveLocked()
    }

    // MARK: - Routines

    public func saveRoutine(_ routine: Routine) {
        lock.lock()
        defer { lock.unlock() }
        var normalized = routine
        let normSupersets = RoutineSupersets.normalize(normalized.orderedExercises.map(\.supersetId))
        var ordered = normalized.orderedExercises
        for i in ordered.indices {
            ordered[i].position = i
            ordered[i].supersetId = normSupersets[i]
        }
        normalized.exercises = ordered
        normalized.updatedAt = Int64(Date().timeIntervalSince1970 * 1000)

        if let idx = routines.firstIndex(where: { $0.id == normalized.id }) {
            routines[idx] = normalized
        } else {
            routines.append(normalized)
        }
        saveLocked()
    }

    public func duplicateRoutine(id: String) -> Routine? {
        lock.lock()
        defer { lock.unlock() }
        guard let src = routines.first(where: { $0.id == id }) else { return nil }
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        // Map superset IDs so duplicates don't share IDs
        var ssMap: [String: String] = [:]
        let copiedItems = src.orderedExercises.enumerated().map { idx, item -> RoutineExercise in
            let newSS: String? = item.supersetId.map { old in
                if let mapped = ssMap[old] { return mapped }
                let fresh = RoutineSupersets.newId()
                ssMap[old] = fresh
                return fresh
            }
            return RoutineExercise(
                id: UUID().uuidString,
                exerciseId: item.exerciseId,
                position: idx,
                targetSetsCount: item.targetSetsCount,
                repsMin: item.repsMin,
                repsMax: item.repsMax,
                restSeconds: item.restSeconds,
                notes: item.notes,
                setPlan: item.setPlan,
                supersetId: newSS
            )
        }
        let copy = Routine(
            id: UUID().uuidString,
            name: "\(src.name) (Copy)",
            notes: src.notes,
            exercises: copiedItems,
            createdAt: now,
            updatedAt: now
        )
        routines.append(copy)
        saveLocked()
        return copy
    }

    public func deleteRoutine(id: String) {
        lock.lock()
        defer { lock.unlock() }
        routines.removeAll { $0.id == id }
        saveLocked()
    }

    // MARK: - Programs

    public func saveProgram(_ entity: ProgramEntity) {
        lock.lock()
        defer { lock.unlock() }
        if let idx = programs.firstIndex(where: { $0.id == entity.id }) {
            programs[idx] = entity
        } else {
            programs.append(entity)
        }
        saveLocked()
    }

    public func deleteProgramOverride(id: String) {
        lock.lock()
        defer { lock.unlock() }
        programs.removeAll { $0.id == id }
        saveLocked()
    }

    /// Activates (or deactivates when `programId == nil`) a single preset/custom program,
    /// syncing its routines into the routine list while keeping non-preset user routines intact.
    public func setActiveProgram(programId: String?, startMode: ProgramStartMode = .equivalent) {
        lock.lock()
        defer { lock.unlock() }
        routines.removeAll { Programs.isPresetRoutine($0.id) }
        settings.activeProgramId = programId
        settings.programStartMode = startMode
        settings.programStartedAt = programId != nil ? Int64(Date().timeIntervalSince1970 * 1000) : 0

        if let pid = programId, let info = Programs.findProgram(pid, overrides: programs) {
            let generated = Programs.routinesFor(program: info, settings: settings)
            routines.insert(contentsOf: generated, at: 0)
        }
        saveLocked()
    }

    public func resyncActiveProgramRoutines() {
        lock.lock()
        defer { lock.unlock() }
        routines.removeAll { Programs.isPresetRoutine($0.id) }
        if let pid = settings.activeProgramId, let info = Programs.findProgram(pid, overrides: programs) {
            let generated = Programs.routinesFor(program: info, settings: settings)
            routines.insert(contentsOf: generated, at: 0)
        }
        saveLocked()
    }

    // MARK: - Settings

    public func updateSettings(_ mutate: (inout AppSettings) -> Void) {
        lock.lock()
        defer { lock.unlock() }
        mutate(&settings)
        saveLocked()
    }

    public func setWeightUnit(_ unit: WeightUnit) {
        updateSettings { $0.switchUnit(to: unit) }
    }

    public func setDefaultFormula(_ formula: OneRmFormula) {
        updateSettings { $0.oneRmFormula = formula }
    }

    public func updateBarbellWeight(_ weight: Double) {
        updateSettings { $0.barWeight = weight }
    }

    public func updatePlateInventory(_ inventory: [Double: Int]) {
        updateSettings { $0.plates = inventory }
    }

    // MARK: - Export & Import

    public func exportFullJson() -> String {
        lock.lock()
        defer { lock.unlock() }
        let payload = IronLogPayload(
            schemaVersion: 2,
            hasSeeded: true,
            exercises: exercises.filter { !$0.isBuiltIn || $0.isFavorite || $0.isArchived || $0.demoSpec != nil },
            workouts: workouts,
            routines: routines,
            programs: programs,
            settings: settings
        )
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        guard let data = try? encoder.encode(payload), let str = String(data: data, encoding: .utf8) else { return "{}" }
        return str
    }

    public func exportTemplatesJson() -> String {
        lock.lock()
        defer { lock.unlock() }
        let payload = TemplatesExportPayload(
            unit: settings.unit,
            routines: routines.filter { !Programs.isPresetRoutine($0.id) },
            programs: programs
        )
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        guard let data = try? encoder.encode(payload), let str = String(data: data, encoding: .utf8) else { return "{}" }
        return str
    }

    public func importFullJson(_ text: String, mode: ImportMode) throws -> ImportReport {
        let cleaned = RoutineImporter.stripMarkdownFences(text)
        guard let data = cleaned.data(using: .utf8) else { throw RoutineImportError.emptyInput }
        let decoder = JSONDecoder()

        if let payload = try? decoder.decode(IronLogPayload.self, from: data),
           (!payload.workouts.isEmpty || !payload.exercises.isEmpty || payload.schemaVersion >= 2) {
            lock.lock()
            defer { lock.unlock() }
            var report = ImportReport()
            if mode == .replace {
                let builtIns = ExerciseSeed.defaultExercises()
                let custom = payload.exercises.filter { !$0.isBuiltIn }
                var byId = Dictionary(uniqueKeysWithValues: builtIns.map { ($0.id, $0) })
                for ex in payload.exercises { byId[ex.id] = ex }
                exercises = Array(byId.values)
                workouts = payload.workouts
                routines = payload.routines
                programs = payload.programs
                settings = payload.settings
                report.exercisesCreated = custom.count
                report.workouts = payload.workouts.count
                report.routines = payload.routines.count
                report.programs = payload.programs.count
                report.sets = payload.workouts.reduce(0) { $0 + $1.completedSetsCount }
            } else {
                var exIds = Set(exercises.map(\.id))
                for ex in payload.exercises {
                    if !exIds.contains(ex.id) {
                        exercises.append(ex)
                        exIds.insert(ex.id)
                        report.exercisesCreated += 1
                    }
                }
                var wIds = Set(workouts.map(\.id))
                for w in payload.workouts where !wIds.contains(w.id) {
                    workouts.append(w)
                    wIds.insert(w.id)
                    report.workouts += 1
                    report.sets += w.completedSetsCount
                }
                var rIds = Set(routines.map(\.id))
                for r in payload.routines {
                    if let idx = routines.firstIndex(where: { $0.id == r.id }) {
                        routines[idx] = r
                    } else if !rIds.contains(r.id) {
                        routines.append(r)
                        rIds.insert(r.id)
                    }
                    report.routines += 1
                }
                for p in payload.programs {
                    if let idx = programs.firstIndex(where: { $0.id == p.id }) {
                        programs[idx] = p
                    } else {
                        programs.append(p)
                    }
                    report.programs += 1
                }
            }
            saveLocked()
            return report
        }

        if let templates = try? decoder.decode(TemplatesExportPayload.self, from: data) {
            lock.lock()
            defer { lock.unlock() }
            var report = ImportReport()
            for r in templates.routines {
                if let idx = routines.firstIndex(where: { $0.id == r.id }) {
                    routines[idx] = r
                } else {
                    routines.append(r)
                }
                report.routines += 1
            }
            for p in templates.programs {
                if let idx = programs.firstIndex(where: { $0.id == p.id }) {
                    programs[idx] = p
                } else {
                    programs.append(p)
                }
                report.programs += 1
            }
            saveLocked()
            return report
        }

        // Fallback: flexible RoutineImporter JSON (Claude / Strong / standalone routines)
        return try importRoutinesText(text, assumedUnit: settings.unit)
    }

    public func importRoutinesText(_ text: String, assumedUnit: WeightUnit) throws -> ImportReport {
        let parsed = try RoutineImporter.parse(text, assumedUnit: assumedUnit)
        lock.lock()
        defer { lock.unlock() }
        let (importedRoutines, newExercises) = RoutineImporter.materialize(
            parsed: parsed,
            existingExercises: exercises,
            existingRoutines: routines
        )
        exercises.append(contentsOf: newExercises)
        for r in importedRoutines {
            if let idx = routines.firstIndex(where: { $0.id == r.id }) {
                routines[idx] = r
            } else {
                routines.append(r)
            }
        }
        saveLocked()
        var report = ImportReport()
        report.routines = importedRoutines.count
        report.exercisesCreated = newExercises.count
        report.sets = importedRoutines.reduce(0) { $0 + $1.totalSets }
        return report
    }

    public func exportCsv() -> String {
        lock.lock()
        defer { lock.unlock() }

        let unit = settings.unit
        var lines: [String] = ["date,workout,exercise,set_number,set_type,weight_\(unit.label),weight_kg,reps,duration_sec,rpe,completed"]
        let exMap = Dictionary(uniqueKeysWithValues: exercises.map { ($0.id, $0.name) })
        let dateFormatter = DateFormatter()
        dateFormatter.dateFormat = "yyyy-MM-dd HH:mm"

        for w in workouts.sorted(by: { $0.startedAt < $1.startedAt }) {
            let dateStr = dateFormatter.string(from: Date(timeIntervalSince1970: Double(w.startedAt) / 1000.0))
            for we in w.orderedExercises {
                let exName = (exMap[we.exerciseId] ?? we.exerciseId).replacingOccurrences(of: "\"", with: "\"\"")
                let wName = w.name.replacingOccurrences(of: "\"", with: "\"\"")
                for (i, s) in we.orderedSets.enumerated() {
                    let line = [
                        dateStr,
                        "\"\(wName)\"",
                        "\"\(exName)\"",
                        "\(i + 1)",
                        s.type.androidKey,
                        String(format: "%.2f", unit.fromKg(s.weightKg)),
                        String(format: "%.2f", s.weightKg),
                        "\(s.reps)",
                        "\(s.durationSec)",
                        s.rpe.map { String(format: "%.1f", $0) } ?? "",
                        s.completed ? "1" : "0"
                    ].joined(separator: ",")
                    lines.append(line)
                }
            }
        }
        return lines.joined(separator: "\n") + "\n"
    }

    public func eraseAllWorkoutData() {
        lock.lock()
        defer { lock.unlock() }
        workouts = []
        routines = []
        programs = []
        exercises = ExerciseSeed.defaultExercises()
        settings.activeProgramId = nil
        settings.programStartedAt = 0
        hasSeeded = true
        saveLocked()
    }
}
