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
        return parts.isEmpty ? "Nothing was imported." : "Imported " + parts.joined(separator: ", ") + "."
    }

    public var isEmpty: Bool { workouts == 0 && exercisesCreated == 0 && routines == 0 && programs == 0 }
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
    /// A backup made by the Android app. Its settings have another form, so they are not taken over.
    public var isFromAndroid = false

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

    private enum AndroidKeys: String, CodingKey { case format }

    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        schemaVersion = try c.decodeIfPresent(Int.self, forKey: .schemaVersion) ?? 1
        hasSeeded = try c.decodeIfPresent(Bool.self, forKey: .hasSeeded) ?? true
        exercises = try c.decodeIfPresent([Exercise].self, forKey: .exercises) ?? []
        workouts = try c.decodeIfPresent([Workout].self, forKey: .workouts) ?? []
        routines = try c.decodeIfPresent([Routine].self, forKey: .routines) ?? []
        programs = try c.decodeIfPresent([ProgramEntity].self, forKey: .programs) ?? []
        isFromAndroid = try decoder.container(keyedBy: AndroidKeys.self).decodeIfPresent(String.self, forKey: .format) == "ironlog"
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

/// Stars on built-in exercises, which older Android backups list on their own.
private struct AndroidExtras: Decodable {
    let favoriteBuiltIns: [String]?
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
    public let file: DataFile
    private let lock = NSLock()

    public private(set) var hasSeeded: Bool = false
    public private(set) var exercises: [Exercise] = []
    public private(set) var workouts: [Workout] = []
    public private(set) var routines: [Routine] = []
    public private(set) var programs: [ProgramEntity] = []
    public private(set) var settings: AppSettings = AppSettings()
    /// Goes up with every change, so that a view model knows when something it worked out is out of date.
    public private(set) var revision = 0

    // Legacy convenience properties
    public var weightUnit: WeightUnit { settings.unit }
    public var defaultFormula: OneRmFormula { settings.oneRmFormula }
    public var barbellWeight: Double { settings.barWeight }
    public var plateInventory: [Double: Int] { settings.plates }

    /// - Parameter saveDelay: how long changes are collected before they are written; 0 writes at once.
    public init(baseDirectory: URL, saveDelay: TimeInterval = 0) {
        self.baseDirectory = baseDirectory
        self.file = DataFile(url: baseDirectory.appendingPathComponent("iron_log.json"), delay: saveDelay)
        load()
    }

    public static func defaultLocation() -> URL {
        let docs = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask).first!
        return docs.appendingPathComponent("IronLog", isDirectory: true)
    }

    public func load() {
        lock.lock()
        defer { lock.unlock() }

        guard let payload = file.load({ try JSONDecoder().decode(IronLogPayload.self, from: $0) }) else {
            // The first start: the built-in exercises and a few routines to begin with, but no invented workouts.
            // When there is a file that could not be read, `file` does not save this over it.
            exercises = ExerciseSeed.defaultExercises()
            routines = ExerciseSeed.defaultRoutines()
            workouts = []
            programs = []
            settings = AppSettings()
            hasSeeded = true
            saveLocked()
            return
        }

        hasSeeded = payload.hasSeeded
        workouts = Self.tidyUnfinished(payload.workouts)
        routines = payload.routines
        programs = payload.programs
        settings = payload.settings
        exercises = Self.withBuiltIns(payload.exercises)
        revision += 1
        if payload.schemaVersion < Self.schemaVersion || workouts != payload.workouts { saveLocked() }
    }

    public func save() {
        lock.lock()
        defer { lock.unlock() }
        saveLocked()
    }

    /// Writes what is still waiting. Call it when the app leaves the screen.
    public func flush() { file.flush() }

    private static let schemaVersion = 3

    private func saveLocked() {
        revision += 1
        let payload = IronLogPayload(
            schemaVersion: Self.schemaVersion,
            hasSeeded: true,
            exercises: exercises,
            workouts: workouts,
            routines: routines,
            programs: programs,
            settings: settings
        )
        file.save {
            var stored = payload
            stored.exercises = Self.changedExercises(payload.exercises)
            let encoder = JSONEncoder()
            encoder.outputFormatting = [.sortedKeys]
            return try encoder.encode(stored)
        }
    }

    // MARK: - Built-in exercises

    private static let builtInExercises = ExerciseSeed.defaultExercises()
    private static let builtInById = Dictionary(builtInExercises.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })

    /// The exercises worth storing: the user's own ones, and built-in ones that were changed in any way.
    static func changedExercises(_ all: [Exercise]) -> [Exercise] {
        all.filter { exercise in
            guard var original = builtInById[exercise.id] else { return true }
            original.updatedAt = exercise.updatedAt
            return original != exercise
        }
    }

    /// All built-in exercises, with the stored ones in place of the originals and the user's own ones at the end.
    static func withBuiltIns(_ stored: [Exercise]) -> [Exercise] {
        let storedById = Dictionary(stored.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })
        var seen = Set(builtInById.keys)
        return builtInExercises.map { storedById[$0.id] ?? $0 } + stored.filter { seen.insert($0.id).inserted }
    }

    // MARK: - Unfinished workouts

    /// Only one workout can be in progress. Of any others that were left open, those with completed sets are
    /// finished, so that they show up in the history, and empty ones are dropped.
    static func tidyUnfinished(_ workouts: [Workout]) -> [Workout] {
        let open = workouts.filter { $0.finishedAt == nil }
        guard open.count > 1, let current = open.max(by: { $0.startedAt < $1.startedAt }) else { return workouts }
        return workouts.compactMap { workout in
            guard workout.finishedAt == nil, workout.id != current.id else { return workout }
            return closed(workout)
        }
    }

    private static func closed(_ workout: Workout) -> Workout? {
        guard workout.completedSetsCount > 0 else { return nil }
        var copy = workout
        copy.exercises = copy.exercises.compactMap { entry in
            var kept = entry
            kept.sets = entry.sets.filter(\.completed)
            return kept.sets.isEmpty ? nil : kept
        }
        let lastSet = copy.exercises.flatMap(\.sets).compactMap(\.completedAt).max()
        copy.finishedAt = max(workout.startedAt, lastSet ?? workout.startedAt)
        return copy
    }

    /// The workout to carry on with after a start of the app.
    public var unfinishedWorkout: Workout? {
        workouts.filter { $0.finishedAt == nil }.max { $0.startedAt < $1.startedAt }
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
        let tidied = workout.tidied
        if let idx = workouts.firstIndex(where: { $0.id == workout.id }) {
            workouts[idx] = tidied
        } else {
            workouts.append(tidied)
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
            schemaVersion: Self.schemaVersion,
            hasSeeded: true,
            exercises: Self.changedExercises(exercises),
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
           (!payload.workouts.isEmpty || !payload.exercises.isEmpty || payload.isFromAndroid || payload.schemaVersion >= 2) {
            lock.lock()
            defer { lock.unlock() }
            var report = ImportReport()
            let favorites = Set((try? decoder.decode(AndroidExtras.self, from: data))?.favoriteBuiltIns ?? [])
            if mode == .replace {
                guard !(payload.workouts.isEmpty && payload.exercises.isEmpty && payload.routines.isEmpty && payload.programs.isEmpty) else {
                    throw RoutineImportError.unexpectedShape("This file is empty, so nothing was replaced.")
                }
                exercises = Self.withBuiltIns(payload.exercises)
                workouts = Self.tidyUnfinished(payload.workouts.map(\.tidied))
                routines = payload.routines
                programs = payload.programs
                if !payload.isFromAndroid { settings = payload.settings }
                report.exercisesCreated = payload.exercises.filter { !$0.isBuiltIn }.count
                report.workouts = workouts.count
                report.routines = payload.routines.count
                report.programs = payload.programs.count
                report.sets = workouts.reduce(0) { $0 + $1.completedSetsCount }
            } else {
                var exIds = Set(exercises.map(\.id))
                for ex in payload.exercises where exIds.insert(ex.id).inserted {
                    exercises.append(ex)
                    report.exercisesCreated += 1
                }
                var wIds = Set(workouts.map(\.id))
                for imported in payload.workouts where wIds.insert(imported.id).inserted {
                    // The workout that is running here stays the only one in progress.
                    guard let w = imported.finishedAt == nil ? Self.closed(imported) : imported else { continue }
                    workouts.append(w.tidied)
                    report.workouts += 1
                    report.sets += w.completedSetsCount
                }
                var rIds = Set(routines.map(\.id))
                for r in payload.routines {
                    if let idx = routines.firstIndex(where: { $0.id == r.id }) {
                        guard routines[idx] != r else { continue }
                        routines[idx] = r
                    } else if !rIds.contains(r.id) {
                        routines.append(r)
                        rIds.insert(r.id)
                    }
                    report.routines += 1
                }
                for p in payload.programs {
                    if let idx = programs.firstIndex(where: { $0.id == p.id }) {
                        guard programs[idx] != p else { continue }
                        programs[idx] = p
                    } else {
                        programs.append(p)
                    }
                    report.programs += 1
                }
            }
            for i in exercises.indices where favorites.contains(exercises[i].id) { exercises[i].isFavorite = true }
            saveLocked()
            guard !report.isEmpty else { throw RoutineImportError.unexpectedShape("There is nothing in this file that is not here already.") }
            return report
        }

        if let templates = try? decoder.decode(TemplatesExportPayload.self, from: data),
           !templates.routines.isEmpty || !templates.programs.isEmpty {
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
        let parsed = try RoutineImporter.parse(text, assumedUnit: assumedUnit).filter { !$0.exercises.isEmpty }
        guard !parsed.isEmpty else { throw RoutineImportError.unexpectedShape("There is no routine with exercises in this text.") }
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
        let exMap = Dictionary(exercises.map { ($0.id, $0.name) }, uniquingKeysWith: { first, _ in first })
        let dateFormatter = DateFormatter()
        dateFormatter.locale = Locale(identifier: "en_US_POSIX") // Otherwise a phone set to 12 hours writes "6:00 PM".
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
