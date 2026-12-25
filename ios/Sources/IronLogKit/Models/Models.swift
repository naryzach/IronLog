import Foundation

public enum MuscleGroup: String, Codable, CaseIterable, Sendable {
    case chest = "Chest"
    case back = "Back"
    case shoulders = "Shoulders"
    case arms = "Arms"
    case core = "Core"
    case legs = "Legs"

    public var label: String { rawValue }

    public var ordinal: Int {
        switch self {
        case .chest: return 0
        case .back: return 1
        case .shoulders: return 2
        case .arms: return 3
        case .core: return 4
        case .legs: return 5
        }
    }
}

public enum Muscle: String, Codable, CaseIterable, Sendable, Hashable {
    case chest = "Chest"
    case lats = "Lats"
    case upperBack = "Mid back"
    case traps = "Traps"
    case lowerBack = "Lower back"
    case frontDelts = "Front delts"
    case sideDelts = "Side delts"
    case rearDelts = "Rear delts"
    case biceps = "Biceps"
    case triceps = "Triceps"
    case forearms = "Forearms"
    case abs = "Abs"
    case obliques = "Obliques"
    case glutes = "Glutes"
    case quads = "Quads"
    case hamstrings = "Hamstrings"
    case adductors = "Adductors"
    case abductors = "Abductors"
    case calves = "Calves"

    public var label: String { rawValue }

    public var androidKey: String {
        switch self {
        case .chest: return "CHEST"
        case .lats: return "LATS"
        case .upperBack: return "UPPER_BACK"
        case .traps: return "TRAPS"
        case .lowerBack: return "LOWER_BACK"
        case .frontDelts: return "FRONT_DELTS"
        case .sideDelts: return "SIDE_DELTS"
        case .rearDelts: return "REAR_DELTS"
        case .biceps: return "BICEPS"
        case .triceps: return "TRICEPS"
        case .forearms: return "FOREARMS"
        case .abs: return "ABS"
        case .obliques: return "OBLIQUES"
        case .glutes: return "GLUTES"
        case .quads: return "QUADS"
        case .hamstrings: return "HAMSTRINGS"
        case .adductors: return "ADDUCTORS"
        case .abductors: return "ABDUCTORS"
        case .calves: return "CALVES"
        }
    }

    public static func fromAndroidKey(_ raw: String) -> Muscle? {
        let up = raw.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        return Self.allCases.first { $0.androidKey == up || $0.rawValue.uppercased() == up }
    }

    public init(from decoder: Decoder) throws {
        let raw = try decoder.singleValueContainer().decode(String.self)
        self = try Self.fromAndroidKey(raw) ?? decoder.unknown(raw)
    }

    public var ordinal: Int {
        Self.allCases.firstIndex(of: self) ?? 0
    }

    public var group: MuscleGroup {
        switch self {
        case .chest: return .chest
        case .lats, .upperBack, .traps, .lowerBack: return .back
        case .frontDelts, .sideDelts, .rearDelts: return .shoulders
        case .biceps, .triceps, .forearms: return .arms
        case .abs, .obliques: return .core
        case .glutes, .quads, .hamstrings, .adductors, .abductors, .calves: return .legs
        }
    }
}

public enum Equipment: String, Codable, CaseIterable, Sendable, Hashable {
    case barbell = "Barbell"
    case ezBar = "EZ bar"
    case trapBar = "Trap bar"
    case smith = "Smith machine"
    case plateLoaded = "Plate loaded"
    case dumbbell = "Dumbbell"
    case kettlebell = "Kettlebell"
    case machine = "Machine"
    case cable = "Cable"
    case bodyweight = "Bodyweight"
    case band = "Band"
    case other = "Other"

    public var label: String { rawValue }

    public var androidKey: String {
        switch self {
        case .barbell: return "BARBELL"
        case .ezBar: return "EZ_BAR"
        case .trapBar: return "TRAP_BAR"
        case .smith: return "SMITH"
        case .plateLoaded: return "PLATE_LOADED"
        case .dumbbell: return "DUMBBELL"
        case .kettlebell: return "KETTLEBELL"
        case .machine: return "MACHINE"
        case .cable: return "CABLE"
        case .bodyweight: return "BODYWEIGHT"
        case .band: return "BAND"
        case .other: return "OTHER"
        }
    }

    public static func fromAndroidKey(_ raw: String) -> Equipment? {
        let up = raw.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        return Self.allCases.first { $0.androidKey == up || $0.rawValue.uppercased() == up }
    }

    public init(from decoder: Decoder) throws {
        let raw = try decoder.singleValueContainer().decode(String.self)
        self = Self.fromAndroidKey(raw) ?? .other
    }

    public var isBarLoaded: Bool {
        self == .barbell || self == .ezBar || self == .trapBar || self == .smith || self == .plateLoaded
    }

    public var supportsPlateView: Bool {
        isBarLoaded || self == .dumbbell
    }

    public var sfSymbol: String {
        switch self {
        case .barbell, .ezBar, .trapBar, .smith: return "dumbbell.fill"
        case .plateLoaded: return "circle.dashed"
        case .dumbbell, .kettlebell: return "dumbbell"
        case .machine, .cable: return "gearshape.2.fill"
        case .bodyweight: return "figure.arms.open"
        case .band: return "point.topleft.down.curvedto.point.bottomright.up"
        case .other: return "ellipsis.circle"
        }
    }
}

public enum TrackType: String, Codable, CaseIterable, Sendable {
    case weightReps = "Weight & reps"
    case bodyweightReps = "Bodyweight reps"
    case duration = "Duration"

    public var label: String { rawValue }

    public var androidKey: String {
        switch self {
        case .weightReps: return "WEIGHT_REPS"
        case .bodyweightReps: return "BODYWEIGHT_REPS"
        case .duration: return "DURATION"
        }
    }

    public static func fromAndroidKey(_ raw: String) -> TrackType? {
        let up = raw.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        return Self.allCases.first { $0.androidKey == up || $0.rawValue.uppercased() == up }
    }

    public init(from decoder: Decoder) throws {
        let raw = try decoder.singleValueContainer().decode(String.self)
        self = Self.fromAndroidKey(raw) ?? .weightReps
    }
}

public enum SetType: String, Codable, CaseIterable, Sendable {
    case normal = "Working set"
    case warmup = "Warm-up"
    case drop = "Drop set"
    case failure = "To failure"

    public var label: String { rawValue }

    public var short: String {
        switch self {
        case .normal: return ""
        case .warmup: return "W"
        case .drop: return "D"
        case .failure: return "F"
        }
    }

    public var androidKey: String {
        switch self {
        case .normal: return "NORMAL"
        case .warmup: return "WARMUP"
        case .drop: return "DROP"
        case .failure: return "FAILURE"
        }
    }

    public init(from decoder: Decoder) throws {
        let raw = try decoder.singleValueContainer().decode(String.self).uppercased()
        self = Self.allCases.first { $0.androidKey == raw || $0.rawValue.uppercased() == raw } ?? .normal
    }
}

private extension Decoder {
    func unknown<T>(_ raw: String) throws -> T {
        throw DecodingError.dataCorrupted(.init(codingPath: codingPath, debugDescription: "Unknown value \(raw)"))
    }
}

/// What a set can sensibly hold. Keeps a typing slip or a broken import from crashing the app or stopping it from saving.
public enum Limits {
    public static let maxWeightKg = 10_000.0
    public static let maxReps = 9_999
    public static let maxSeconds = 86_399
    public static let maxSets = 100

    public static func weightKg(_ value: Double) -> Double {
        value.isFinite ? min(maxWeightKg, max(0, value)) : 0
    }

    public static func reps(_ value: Int) -> Int { min(maxReps, max(0, value)) }
    public static func seconds(_ value: Int) -> Int { min(maxSeconds, max(0, value)) }

    /// A whole number from text or a calculation, without the crash that `Int(_:)` has on huge values.
    public static func whole(_ value: Double, max limit: Int) -> Int {
        value.isFinite ? Int(min(Double(limit), max(0, value))) : 0
    }

    /// Reads "82.5" as well as "82,5".
    public static func number(_ text: String) -> Double? {
        let cleaned = text.trimmingCharacters(in: .whitespacesAndNewlines).replacingOccurrences(of: ",", with: ".")
        guard let value = Double(cleaned), value.isFinite else { return nil }
        return value
    }
}

public enum WeightUnit: String, Codable, CaseIterable, Sendable {
    case kg = "kg"
    case lb = "lb"

    public var label: String { rawValue }

    public var perKg: Double {
        switch self {
        case .kg: return 1.0
        case .lb: return 2.2046226218
        }
    }

    public func fromKg(_ val: Double) -> Double { val * perKg }
    public func toKg(_ val: Double) -> Double { val / perKg }

    public var defaultDumbbellStep: Double {
        self == .kg ? 1.25 : 2.5
    }

    public static func localeDefault() -> WeightUnit {
        Locale.current.measurementSystem == .us ? .lb : .kg
    }
}

// MARK: - Exercise Naming

public struct ExerciseTitle: Equatable, Sendable {
    public let name: String
    public let equipment: String
}

public enum ExerciseNaming {
    private static let equipmentTerms: [String: String] = [
        "barbell": "Barbell",
        "dumbbell": "Dumbbell", "dumbbells": "Dumbbell",
        "machine": "Machine",
        "cable": "Cable",
        "kettlebell": "Kettlebell", "kettlebells": "Kettlebell",
        "band": "Band", "bands": "Band", "resistance band": "Band",
        "bodyweight": "Bodyweight", "body weight": "Bodyweight",
        "smith machine": "Smith machine", "smith": "Smith machine",
        "plate loaded": "Plate loaded",
        "ez bar": "EZ bar", "ez curl bar": "EZ bar", "e z curl bar": "EZ bar",
        "trap bar": "Trap bar", "hex bar": "Trap bar",
    ]

    private static let leading: [Equipment: [String]] = [
        .barbell: ["barbell"],
        .dumbbell: ["dumbbell"],
        .cable: ["cable"],
        .machine: ["machine"],
        .smith: ["smith machine", "smith"],
        .plateLoaded: ["plate-loaded", "plate loaded"],
        .ezBar: ["ez-bar", "ez bar", "e-z curl bar", "ez curl bar"],
    ]

    private static let standalone: Set<String> = [
        "squat", "deadlift", "lunge", "shrug", "shrugs", "clean", "snatch"
    ]

    private static func key(_ term: String) -> String {
        term.lowercased()
            .replacingOccurrences(of: "-", with: " ")
            .replacingOccurrences(of: "_", with: " ")
            .split(whereSeparator: { $0.isWhitespace })
            .joined(separator: " ")
    }

    public static func title(name: String, equipment: Equipment) -> ExerciseTitle {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)

        if trimmed.hasSuffix(")"),
           let openIdx = trimmed.lastIndex(of: "("),
           openIdx > trimmed.startIndex {
            let inside = String(trimmed[trimmed.index(after: openIdx)..<trimmed.index(before: trimmed.endIndex)])
            if !inside.contains("(") && !inside.contains(")") {
                if let label = equipmentTerms[key(inside)] {
                    let base = String(trimmed[..<openIdx]).trimmingCharacters(in: .whitespacesAndNewlines)
                    if !base.isEmpty {
                        return ExerciseTitle(name: base, equipment: label)
                    }
                }
            }
        }

        if let words = leading[equipment] {
            let lower = trimmed.lowercased()
            for word in words {
                if lower.hasPrefix(word + " ") {
                    let rest = String(trimmed.dropFirst(word.count + 1)).trimmingCharacters(in: .whitespacesAndNewlines)
                    let parts = rest.split(separator: " ")
                    if parts.count >= 2 || (parts.count == 1 && standalone.contains(parts[0].lowercased())) {
                        let cap = rest.prefix(1).uppercased() + rest.dropFirst()
                        return ExerciseTitle(name: cap, equipment: equipment.label)
                    }
                }
            }
        }

        return ExerciseTitle(name: trimmed, equipment: equipment.label)
    }
}

// MARK: - Core Entities

public struct Exercise: Codable, Identifiable, Equatable, Hashable, Sendable {
    public var id: String
    public var name: String
    public var equipment: Equipment
    public var trackType: TrackType
    public var primaryMuscles: [Muscle]
    public var secondaryMuscles: [Muscle]
    public var instructions: String
    public var tips: String
    public var animationKey: String?
    public var demoSpec: String?
    public var isFavorite: Bool
    public var isArchived: Bool
    public var isBuiltIn: Bool
    public var updatedAt: Int64

    public var displayName: String { ExerciseNaming.title(name: name, equipment: equipment).name }
    public var equipmentLabel: String { ExerciseNaming.title(name: name, equipment: equipment).equipment }

    public func muscleSummary(max: Int = 3) -> String {
        var seen = Set<Muscle>()
        var combined: [Muscle] = []
        for m in primaryMuscles + secondaryMuscles {
            if seen.insert(m).inserted { combined.append(m) }
        }
        let s = combined.prefix(max).map(\.label).joined(separator: " · ")
        return s.isEmpty ? "No muscles set" : s
    }

    public init(
        id: String = UUID().uuidString,
        name: String,
        equipment: Equipment,
        trackType: TrackType = .weightReps,
        primaryMuscles: [Muscle] = [],
        secondaryMuscles: [Muscle] = [],
        instructions: String = "",
        tips: String = "",
        animationKey: String? = nil,
        demoSpec: String? = nil,
        isFavorite: Bool = false,
        isArchived: Bool = false,
        isBuiltIn: Bool = false,
        updatedAt: Int64 = Int64(Date().timeIntervalSince1970 * 1000)
    ) {
        self.id = id
        self.name = name
        self.equipment = equipment
        self.trackType = trackType
        self.primaryMuscles = primaryMuscles
        self.secondaryMuscles = secondaryMuscles
        self.instructions = instructions
        self.tips = tips
        self.animationKey = animationKey
        self.demoSpec = demoSpec
        self.isFavorite = isFavorite
        self.isArchived = isArchived
        self.isBuiltIn = isBuiltIn
        self.updatedAt = updatedAt
    }

    enum CodingKeys: String, CodingKey {
        case id, name, equipment, trackType, primaryMuscles, secondaryMuscles
        case instructions, tips, animationKey, demoSpec, isFavorite, isArchived, isBuiltIn, updatedAt
    }

    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decode(String.self, forKey: .id)
        name = try c.decode(String.self, forKey: .name)
        equipment = try c.decode(Equipment.self, forKey: .equipment)
        trackType = try c.decodeIfPresent(TrackType.self, forKey: .trackType) ?? .weightReps
        primaryMuscles = (try c.decodeIfPresent([String].self, forKey: .primaryMuscles) ?? []).compactMap(Muscle.fromAndroidKey)
        secondaryMuscles = (try c.decodeIfPresent([String].self, forKey: .secondaryMuscles) ?? []).compactMap(Muscle.fromAndroidKey)
        instructions = try c.decodeIfPresent(String.self, forKey: .instructions) ?? ""
        tips = try c.decodeIfPresent(String.self, forKey: .tips) ?? ""
        animationKey = try c.decodeIfPresent(String.self, forKey: .animationKey)
        demoSpec = try c.decodeIfPresent(String.self, forKey: .demoSpec)
        isFavorite = try c.decodeIfPresent(Bool.self, forKey: .isFavorite) ?? false
        isArchived = try c.decodeIfPresent(Bool.self, forKey: .isArchived) ?? false
        isBuiltIn = try c.decodeIfPresent(Bool.self, forKey: .isBuiltIn) ?? false
        updatedAt = try c.decodeIfPresent(Int64.self, forKey: .updatedAt) ?? 0
    }
}

public struct WorkoutSet: Codable, Identifiable, Equatable, Hashable, Sendable {
    public var id: String
    public var position: Int
    public var weightKg: Double
    public var reps: Int
    public var durationSec: Int
    public var rpe: Double?
    public var type: SetType
    public var completed: Bool
    public var completedAt: Int64?
    public var isTrainingWeight: Bool
    public var trainingWeightPercent: Double?
    public var trainingMaxPercent: Double?

    public init(
        id: String = UUID().uuidString,
        position: Int,
        weightKg: Double = 0.0,
        reps: Int = 0,
        durationSec: Int = 0,
        rpe: Double? = nil,
        type: SetType = .normal,
        completed: Bool = false,
        completedAt: Int64? = nil,
        isTrainingWeight: Bool = false,
        trainingWeightPercent: Double? = nil,
        trainingMaxPercent: Double? = nil
    ) {
        self.id = id
        self.position = position
        self.weightKg = weightKg
        self.reps = reps
        self.durationSec = durationSec
        self.rpe = rpe
        self.type = type
        self.completed = completed
        self.completedAt = completedAt
        self.isTrainingWeight = isTrainingWeight
        self.trainingWeightPercent = trainingWeightPercent
        self.trainingMaxPercent = trainingMaxPercent
    }

    enum CodingKeys: String, CodingKey {
        case id, position, weightKg, reps, durationSec, rpe, type, completed, completedAt
        case isTrainingWeight, trainingWeightPercent, trainingMaxPercent
    }

    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decode(String.self, forKey: .id)
        position = try c.decodeIfPresent(Int.self, forKey: .position) ?? 0
        weightKg = Limits.weightKg(try c.decodeIfPresent(Double.self, forKey: .weightKg) ?? 0.0)
        reps = Limits.reps(try c.decodeIfPresent(Int.self, forKey: .reps) ?? 0)
        durationSec = Limits.seconds(try c.decodeIfPresent(Int.self, forKey: .durationSec) ?? 0)
        rpe = try c.decodeIfPresent(Double.self, forKey: .rpe)
        type = try c.decodeIfPresent(SetType.self, forKey: .type) ?? .normal
        completed = try c.decodeIfPresent(Bool.self, forKey: .completed) ?? false
        completedAt = try c.decodeIfPresent(Int64.self, forKey: .completedAt)
        isTrainingWeight = try c.decodeIfPresent(Bool.self, forKey: .isTrainingWeight) ?? false
        trainingWeightPercent = try c.decodeIfPresent(Double.self, forKey: .trainingWeightPercent)
        trainingMaxPercent = try c.decodeIfPresent(Double.self, forKey: .trainingMaxPercent)
    }

    /// The same set with every number inside `Limits`.
    public var limited: WorkoutSet {
        var copy = self
        copy.weightKg = Limits.weightKg(weightKg)
        copy.reps = Limits.reps(reps)
        copy.durationSec = Limits.seconds(durationSec)
        if let rpe, !rpe.isFinite { copy.rpe = nil }
        return copy
    }

    public var isEmpty: Bool { weightKg <= 0 && reps <= 0 && durationSec <= 0 }
}

public struct WorkoutExercise: Codable, Identifiable, Equatable, Hashable, Sendable {
    public var id: String
    public var exerciseId: String
    public var position: Int
    public var notes: String
    public var restSeconds: Int?
    public var supersetId: String?
    public var trainingMaxKg: Double?
    public var defaultTrainingMaxKg: Double?
    public var sets: [WorkoutSet]

    public var orderedSets: [WorkoutSet] {
        sets.sorted { $0.position < $1.position }
    }

    public init(
        id: String = UUID().uuidString,
        exerciseId: String,
        position: Int,
        notes: String = "",
        restSeconds: Int? = nil,
        supersetId: String? = nil,
        trainingMaxKg: Double? = nil,
        defaultTrainingMaxKg: Double? = nil,
        sets: [WorkoutSet] = []
    ) {
        self.id = id
        self.exerciseId = exerciseId
        self.position = position
        self.notes = notes
        self.restSeconds = restSeconds
        self.supersetId = supersetId
        self.trainingMaxKg = trainingMaxKg
        self.defaultTrainingMaxKg = defaultTrainingMaxKg
        self.sets = sets
    }

    enum CodingKeys: String, CodingKey {
        case id, exerciseId, position, notes, restSeconds, supersetId, trainingMaxKg, defaultTrainingMaxKg, sets
    }

    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decode(String.self, forKey: .id)
        exerciseId = try c.decode(String.self, forKey: .exerciseId)
        position = try c.decodeIfPresent(Int.self, forKey: .position) ?? 0
        notes = try c.decodeIfPresent(String.self, forKey: .notes) ?? ""
        restSeconds = try c.decodeIfPresent(Int.self, forKey: .restSeconds)
        supersetId = try c.decodeIfPresent(String.self, forKey: .supersetId)
        trainingMaxKg = try c.decodeIfPresent(Double.self, forKey: .trainingMaxKg)
        defaultTrainingMaxKg = try c.decodeIfPresent(Double.self, forKey: .defaultTrainingMaxKg)
        sets = try c.decodeIfPresent([WorkoutSet].self, forKey: .sets) ?? []
    }
}

public struct Workout: Codable, Identifiable, Equatable, Hashable, Sendable {
    public var id: String
    public var name: String
    public var startedAt: Int64
    public var finishedAt: Int64?
    public var notes: String
    public var routineId: String?
    public var exercises: [WorkoutExercise]

    public var orderedExercises: [WorkoutExercise] {
        exercises.sorted { $0.position < $1.position }
    }

    public init(
        id: String = UUID().uuidString,
        name: String,
        startedAt: Int64 = Int64(Date().timeIntervalSince1970 * 1000),
        finishedAt: Int64? = nil,
        notes: String = "",
        routineId: String? = nil,
        exercises: [WorkoutExercise] = []
    ) {
        self.id = id
        self.name = name
        self.startedAt = startedAt
        self.finishedAt = finishedAt
        self.notes = notes
        self.routineId = routineId
        self.exercises = exercises
    }

    enum CodingKeys: String, CodingKey {
        case id, name, startedAt, finishedAt, notes, routineId, exercises
    }

    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decode(String.self, forKey: .id)
        name = try c.decodeIfPresent(String.self, forKey: .name) ?? "Workout"
        startedAt = try c.decode(Int64.self, forKey: .startedAt)
        finishedAt = try c.decodeIfPresent(Int64.self, forKey: .finishedAt)
        notes = try c.decodeIfPresent(String.self, forKey: .notes) ?? ""
        routineId = try c.decodeIfPresent(String.self, forKey: .routineId)
        exercises = try c.decodeIfPresent([WorkoutExercise].self, forKey: .exercises) ?? []
    }

    /// The same workout with positions that follow the order of the lists, and with numbers inside `Limits`.
    public var tidied: Workout {
        var copy = self
        copy.exercises = orderedExercises
        for i in copy.exercises.indices {
            copy.exercises[i].position = i
            copy.exercises[i].sets = copy.exercises[i].orderedSets.map(\.limited)
            for j in copy.exercises[i].sets.indices { copy.exercises[i].sets[j].position = j }
        }
        return copy
    }

    public var durationMs: Int64 {
        let end = finishedAt ?? Int64(Date().timeIntervalSince1970 * 1000)
        return max(0, end - startedAt)
    }

    public var durationSeconds: Int64 {
        durationMs / 1000
    }

    /// Working volume in kg (excludes warm-up sets, matching Android).
    public var totalVolumeKg: Double {
        exercises.reduce(0.0) { sum, ex in
            sum + ex.sets.filter { $0.completed && $0.type != .warmup }.reduce(0.0) { sSum, s in
                sSum + (s.weightKg * Double(s.reps))
            }
        }
    }

    public var completedSetsCount: Int {
        exercises.reduce(0) { $0 + $1.sets.filter(\.completed).count }
    }
}

/// Flattened completed set record for fast analytics (mirrors Android's `SetRecord`).
public struct SetRecord: Equatable, Sendable {
    public let workoutId: String
    public let date: Int64
    public let exerciseId: String
    public let type: SetType
    public let weightKg: Double
    public let reps: Int
    public let durationSec: Int
    public let rpe: Double?

    public init(
        workoutId: String,
        date: Int64,
        exerciseId: String,
        type: SetType,
        weightKg: Double,
        reps: Int,
        durationSec: Int = 0,
        rpe: Double? = nil
    ) {
        self.workoutId = workoutId
        self.date = date
        self.exerciseId = exerciseId
        self.type = type
        self.weightKg = weightKg
        self.reps = reps
        self.durationSec = durationSec
        self.rpe = rpe
    }

    public static func fromFinishedWorkouts(_ workouts: [Workout]) -> [SetRecord] {
        var out: [SetRecord] = []
        for w in workouts where w.finishedAt != nil {
            for we in w.orderedExercises {
                for s in we.orderedSets where s.completed {
                    out.append(SetRecord(
                        workoutId: w.id,
                        date: w.startedAt,
                        exerciseId: we.exerciseId,
                        type: s.type,
                        weightKg: s.weightKg,
                        reps: s.reps,
                        durationSec: s.durationSec,
                        rpe: s.rpe
                    ))
                }
            }
        }
        return out
    }
}

// MARK: - Routines

public struct RoutineSet: Codable, Identifiable, Equatable, Hashable, Sendable {
    public var id: String
    public var position: Int
    public var targetWeightKg: Double?
    public var targetReps: Int?
    public var type: SetType

    public init(
        id: String = UUID().uuidString,
        position: Int,
        targetWeightKg: Double? = nil,
        targetReps: Int? = 10,
        type: SetType = .normal
    ) {
        self.id = id
        self.position = position
        self.targetWeightKg = targetWeightKg
        self.targetReps = targetReps
        self.type = type
    }
}

public struct RoutineExercise: Codable, Identifiable, Equatable, Hashable, Sendable {
    public var id: String
    public var exerciseId: String
    public var position: Int
    public var targetSetsCount: Int
    public var repsMin: Int
    public var repsMax: Int
    public var restSeconds: Int?
    public var notes: String
    public var setPlan: String?
    public var supersetId: String?

    /// Total sets (includes warm-ups if detailed `setPlan` is set, otherwise `targetSetsCount`).
    public var totalSets: Int {
        if let plan = SetPlan.decode(setPlan) {
            return plan.count
        }
        return max(1, targetSetsCount)
    }

    public var isDetailed: Bool {
        SetPlan.decode(setPlan) != nil
    }

    public init(
        id: String = UUID().uuidString,
        exerciseId: String,
        position: Int,
        targetSetsCount: Int = 3,
        repsMin: Int = 8,
        repsMax: Int = 12,
        restSeconds: Int? = nil,
        notes: String = "",
        setPlan: String? = nil,
        supersetId: String? = nil
    ) {
        self.id = id
        self.exerciseId = exerciseId
        self.position = position
        self.targetSetsCount = min(Limits.maxSets, max(1, targetSetsCount))
        self.repsMin = max(0, repsMin)
        self.repsMax = max(self.repsMin, repsMax)
        self.restSeconds = restSeconds
        self.notes = notes
        self.setPlan = setPlan
        self.supersetId = supersetId
    }

    /// Convenience initializer migrating legacy `[RoutineSet]` arrays.
    public init(
        id: String = UUID().uuidString,
        exerciseId: String,
        position: Int,
        restSeconds: Int? = 90,
        targetSets: [RoutineSet]
    ) {
        let planned = targetSets.sorted { $0.position < $1.position }.map {
            PlannedSet(type: $0.type, weightKg: $0.targetWeightKg, reps: $0.targetReps)
        }
        let workCount = max(1, planned.filter { $0.type != .warmup }.count)
        let reps = planned.compactMap(\.reps)
        self.init(
            id: id,
            exerciseId: exerciseId,
            position: position,
            targetSetsCount: workCount,
            repsMin: reps.min() ?? 8,
            repsMax: reps.max() ?? 12,
            restSeconds: restSeconds,
            notes: "",
            setPlan: planned.isEmpty ? nil : SetPlan.encode(planned),
            supersetId: nil
        )
    }

    enum CodingKeys: String, CodingKey {
        case id, exerciseId, position, targetSetsCount, repsMin, repsMax, restSeconds, notes, setPlan, supersetId
        case targetSets // a list in early versions of this app, a number in a backup of the Android app
    }

    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(String.self, forKey: .id) ?? UUID().uuidString
        exerciseId = try c.decode(String.self, forKey: .exerciseId)
        position = try c.decodeIfPresent(Int.self, forKey: .position) ?? 0
        restSeconds = try c.decodeIfPresent(Int.self, forKey: .restSeconds)
        let plainSets = (try? c.decodeIfPresent(Int.self, forKey: .targetSets)) ?? nil
        let storedSets = try c.decodeIfPresent(Int.self, forKey: .targetSetsCount) ?? plainSets
        notes = try c.decodeIfPresent(String.self, forKey: .notes) ?? ""
        supersetId = try c.decodeIfPresent(String.self, forKey: .supersetId)
        if let encoded = try c.decodeIfPresent(String.self, forKey: .setPlan) {
            setPlan = encoded
            targetSetsCount = min(Limits.maxSets, max(1, storedSets ?? SetPlan.workingSets(SetPlan.decode(encoded) ?? [])))
            repsMin = try c.decodeIfPresent(Int.self, forKey: .repsMin) ?? 8
            repsMax = try c.decodeIfPresent(Int.self, forKey: .repsMax) ?? repsMin
        } else if plainSets == nil, let legacySets = try c.decodeIfPresent([RoutineSet].self, forKey: .targetSets), !legacySets.isEmpty {
            let planned = legacySets.sorted { $0.position < $1.position }.map {
                PlannedSet(type: $0.type, weightKg: $0.targetWeightKg, reps: $0.targetReps)
            }
            setPlan = SetPlan.encode(planned)
            targetSetsCount = max(1, SetPlan.workingSets(planned))
            let range = SetPlan.repsRange(planned)
            repsMin = range?.lowerBound ?? 8
            repsMax = range?.upperBound ?? 12
        } else {
            setPlan = nil
            targetSetsCount = min(Limits.maxSets, max(1, storedSets ?? 3))
            repsMin = Limits.reps(try c.decodeIfPresent(Int.self, forKey: .repsMin) ?? 8)
            repsMax = max(repsMin, Limits.reps(try c.decodeIfPresent(Int.self, forKey: .repsMax) ?? 12))
        }
    }

    public func encode(to encoder: Encoder) throws {
        var c = encoder.container(keyedBy: CodingKeys.self)
        try c.encode(id, forKey: .id)
        try c.encode(exerciseId, forKey: .exerciseId)
        try c.encode(position, forKey: .position)
        try c.encode(targetSetsCount, forKey: .targetSetsCount)
        try c.encode(repsMin, forKey: .repsMin)
        try c.encode(repsMax, forKey: .repsMax)
        try c.encodeIfPresent(restSeconds, forKey: .restSeconds)
        try c.encode(notes, forKey: .notes)
        try c.encodeIfPresent(setPlan, forKey: .setPlan)
        try c.encodeIfPresent(supersetId, forKey: .supersetId)
    }
}

public struct Routine: Codable, Identifiable, Equatable, Hashable, Sendable {
    public var id: String
    public var name: String
    public var notes: String
    public var exercises: [RoutineExercise]
    public var createdAt: Int64
    public var updatedAt: Int64

    public var orderedExercises: [RoutineExercise] {
        exercises.sorted { $0.position < $1.position }
    }

    public var totalSets: Int {
        exercises.reduce(0) { $0 + $1.totalSets }
    }

    /// The same routine with its exercises numbered in the order the list has now.
    public var renumbered: Routine {
        var copy = self
        for i in copy.exercises.indices { copy.exercises[i].position = i }
        return copy
    }

    public init(
        id: String = UUID().uuidString,
        name: String,
        notes: String = "",
        exercises: [RoutineExercise] = [],
        createdAt: Int64 = Int64(Date().timeIntervalSince1970 * 1000),
        updatedAt: Int64 = Int64(Date().timeIntervalSince1970 * 1000)
    ) {
        self.id = id
        self.name = name
        self.notes = notes
        self.exercises = exercises
        self.createdAt = createdAt
        self.updatedAt = updatedAt
    }

    enum CodingKeys: String, CodingKey {
        case id, name, notes, exercises, createdAt, updatedAt
    }

    /// What the Android app calls the list of exercises.
    private enum AndroidKeys: String, CodingKey { case items }

    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decode(String.self, forKey: .id)
        name = try c.decode(String.self, forKey: .name)
        notes = try c.decodeIfPresent(String.self, forKey: .notes) ?? ""
        let android = try decoder.container(keyedBy: AndroidKeys.self)
        exercises = try c.decodeIfPresent([RoutineExercise].self, forKey: .exercises)
            ?? android.decodeIfPresent([RoutineExercise].self, forKey: .items) ?? []
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        createdAt = try c.decodeIfPresent(Int64.self, forKey: .createdAt) ?? now
        updatedAt = try c.decodeIfPresent(Int64.self, forKey: .updatedAt) ?? now
    }
}

// MARK: - Programs Persistence Entity

public struct ProgramEntity: Codable, Identifiable, Equatable, Hashable, Sendable {
    public var id: String
    public var name: String
    public var groupName: String
    public var summary: String
    public var daysJson: String
    public var isBuiltIn: Bool
    public var isRemoved: Bool
    public var updatedAt: Int64

    public init(
        id: String,
        name: String,
        groupName: String = "Custom",
        summary: String = "",
        daysJson: String = "[]",
        isBuiltIn: Bool = false,
        isRemoved: Bool = false,
        updatedAt: Int64 = Int64(Date().timeIntervalSince1970 * 1000)
    ) {
        self.id = id
        self.name = name
        self.groupName = groupName
        self.summary = summary
        self.daysJson = daysJson
        self.isBuiltIn = isBuiltIn
        self.isRemoved = isRemoved
        self.updatedAt = updatedAt
    }

    enum CodingKeys: String, CodingKey {
        case id, name, groupName, summary, daysJson, isBuiltIn, isRemoved, updatedAt
    }

    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decode(String.self, forKey: .id)
        name = try c.decode(String.self, forKey: .name)
        groupName = try c.decodeIfPresent(String.self, forKey: .groupName) ?? "Custom"
        summary = try c.decodeIfPresent(String.self, forKey: .summary) ?? ""
        daysJson = try c.decodeIfPresent(String.self, forKey: .daysJson) ?? "[]"
        isBuiltIn = try c.decodeIfPresent(Bool.self, forKey: .isBuiltIn) ?? false
        isRemoved = try c.decodeIfPresent(Bool.self, forKey: .isRemoved) ?? false
        updatedAt = try c.decodeIfPresent(Int64.self, forKey: .updatedAt) ?? 0
    }
}

// MARK: - Settings

public enum ThemeMode: String, Codable, CaseIterable, Sendable {
    case system = "System"
    case light = "Light"
    case dark = "Dark"

    public var label: String { rawValue }
}

public enum BackgroundStyle: String, Codable, CaseIterable, Sendable {
    case clean = "Clean"
    case warm = "Warm"
    case neutral = "Neutral"
    case pure = "Pure"

    public var label: String { rawValue }
}

public enum ColorSlot: String, Codable, CaseIterable, Sendable, Hashable {
    case accent = "ACCENT"
    case secondary = "SECONDARY"
    case musclePrimary = "MUSCLE_PRIMARY"
    case muscleSecondary = "MUSCLE_SECONDARY"

    public var label: String {
        switch self {
        case .accent: return "Accent"
        case .secondary: return "Secondary"
        case .musclePrimary: return "Muscle highlight (main)"
        case .muscleSecondary: return "Muscle highlight (assisting)"
        }
    }

    public var hint: String {
        switch self {
        case .accent: return "Buttons, links, the active tab and highlights."
        case .secondary: return "Chips, the tab indicator, charts and equipment."
        case .musclePrimary: return "The muscles an exercise mainly works."
        case .muscleSecondary: return "The muscles that help."
        }
    }

    public var defaultARGB: UInt32 {
        switch self {
        case .accent: return 0xFF2563EB
        case .secondary: return 0xFF475569
        case .musclePrimary: return 0xFFE5484D
        case .muscleSecondary: return 0xFFF5A524
        }
    }

    public var presets: [UInt32] {
        switch self {
        case .accent:
            return [0xFF2563EB, 0xFFD2470B, 0xFFC62828, 0xFFD81B60, 0xFF8E3FD1, 0xFF4A55C7, 0xFF00796B, 0xFF2E7D32, 0xFF8A8D00, 0xFFB26A00, 0xFF546E7A]
        case .secondary:
            return [0xFF475569, 0xFF3F6B86, 0xFF546E7A, 0xFF00796B, 0xFF6B7A3A, 0xFF7B4A7D, 0xFF8A6D3B, 0xFF4A4F57, 0xFFB5472B]
        case .musclePrimary:
            return [0xFFE5484D, 0xFFF76B15, 0xFFE93D82, 0xFFC026D3, 0xFF3E63DD, 0xFF30A46C, 0xFF05A2C2]
        case .muscleSecondary:
            return [0xFFF5A524, 0xFFE5C000, 0xFFF28C28, 0xFF8DB600, 0xFF3BA8E0, 0xFF9B8AFB, 0xFF56C2A0]
        }
    }
}

public enum WeekStartPref: String, Codable, CaseIterable, Sendable {
    case system = "System"
    case monday = "Monday"
    case sunday = "Sunday"

    public var label: String { rawValue }

    /// Calendar weekday index: 1 = Sunday, 2 = Monday.
    public var firstWeekday: Int {
        switch self {
        case .system: return Calendar.current.firstWeekday
        case .monday: return 2
        case .sunday: return 1
        }
    }

    public var shortLabel: String {
        firstWeekday == 1 ? "Sun" : "Mon"
    }
}

public enum VolumeSortOrder: String, Codable, CaseIterable, Sendable {
    case sets = "Sets"
    case group = "Group"
    case zone = "Zone"

    public var label: String { rawValue }
}

public enum ProgramStartMode: String, Codable, CaseIterable, Sendable {
    case equivalent = "Continue at equivalent weights"
    case fresh1RM = "Start fresh from 1RMs"

    public var label: String { rawValue }
}

public enum EquipmentDefaults {
    public static func bar(_ unit: WeightUnit) -> Double { unit == .kg ? 20.0 : 45.0 }
    public static func ezBar(_ unit: WeightUnit) -> Double { unit == .kg ? 10.0 : 20.0 }
    public static func trapBar(_ unit: WeightUnit) -> Double { unit == .kg ? 25.0 : 55.0 }
    public static func smithBar(_ unit: WeightUnit) -> Double { unit == .kg ? 15.0 : 35.0 }
    public static func plateLoadedBar(_ unit: WeightUnit) -> Double { 0.0 }
    public static func dumbbellHandle(_ unit: WeightUnit) -> Double { unit == .kg ? 2.5 : 5.0 }

    public static func plates(_ unit: WeightUnit) -> [Double: Int] {
        unit == .kg
            ? [25.0: 4, 20.0: 8, 15.0: 4, 10.0: 8, 5.0: 6, 2.5: 6, 1.25: 4, 0.5: 2]
            : [45.0: 8, 35.0: 2, 25.0: 4, 10.0: 6, 5.0: 4, 2.5: 4, 1.25: 2]
    }

    public static func dumbbellPlates(_ unit: WeightUnit) -> [Double: Int] {
        unit == .kg
            ? [5.0: 4, 2.5: 4, 1.25: 4, 0.5: 2]
            : [10.0: 4, 5.0: 4, 2.5: 4, 1.25: 2]
    }
}

public struct AppSettings: Codable, Equatable, Sendable {
    public var unit: WeightUnit
    public var theme: ThemeMode
    public var background: BackgroundStyle
    public var defaultRestSeconds: Int
    public var autoStartRest: Bool
    public var keepScreenOn: Bool
    public var oneRmFormula: OneRmFormula

    // Equipment (in current unit)
    public var barWeight: Double
    public var ezBarWeight: Double
    public var trapBarWeight: Double
    public var smithBarWeight: Double
    public var plateLoadedBarWeight: Double
    public var plates: [Double: Int]
    public var dumbbellHandleWeight: Double
    public var dumbbellPlates: [Double: Int]
    public var dumbbellPlateLoaded: Bool

    // Logging & UI preferences
    public var focusMode: Bool
    public var previousFromSameWorkout: Bool
    public var pinWorkoutStats: Bool
    public var pinFocusStats: Bool
    public var weightSteps: [Double]
    public var secondSteps: [Int]
    public var historyCompact: Bool
    public var exerciseTab: Int
    public var confirmFinishWorkout: Bool
    public var unifiedExerciseTimeframe: Bool

    // Volume landmarks
    public var volumeLandmarksEnabled: Bool
    public var countSecondaryMusclesHalf: Bool
    public var excludedSecondaryMuscles: Set<String>
    public var weekStart: WeekStartPref
    public var volumeSortOrder: VolumeSortOrder

    // Programs
    public var activeProgramId: String?
    public var programStartedAt: Int64
    public var programStartMode: ProgramStartMode
    public var programOneRmKg: [String: Double]
    public var trainingMaxKg: [String: Double]
    public var fiveThreeOneWeek: Int
    public var progressionMicroStep: Bool
    public var lpMissDeloadThreshold: Int
    public var gzclT1ResetPercent: Int
    public var gzclStartT1Stage: Int
    public var gzclStartT2Stage: Int
    public var texasVolumePercent: Int
    public var doubleProgressionStrict: Bool

    // Appearance & plate colors
    public var colors: [String: UInt32]
    public var plateColors: [Double: UInt32]

    public init(
        unit: WeightUnit = .lb,
        theme: ThemeMode = .system,
        background: BackgroundStyle = .clean,
        defaultRestSeconds: Int = 90,
        autoStartRest: Bool = true,
        keepScreenOn: Bool = true,
        oneRmFormula: OneRmFormula = .epley,
        barWeight: Double? = nil,
        ezBarWeight: Double? = nil,
        trapBarWeight: Double? = nil,
        smithBarWeight: Double? = nil,
        plateLoadedBarWeight: Double? = nil,
        plates: [Double: Int]? = nil,
        dumbbellHandleWeight: Double? = nil,
        dumbbellPlates: [Double: Int]? = nil,
        dumbbellPlateLoaded: Bool = false,
        focusMode: Bool = false,
        previousFromSameWorkout: Bool = false,
        pinWorkoutStats: Bool = true,
        pinFocusStats: Bool = false,
        weightSteps: [Double]? = nil,
        secondSteps: [Int] = StepSizes.defaultSeconds,
        historyCompact: Bool = false,
        exerciseTab: Int = 0,
        confirmFinishWorkout: Bool = true,
        unifiedExerciseTimeframe: Bool = false,
        volumeLandmarksEnabled: Bool = false,
        countSecondaryMusclesHalf: Bool = true,
        excludedSecondaryMuscles: Set<String> = [],
        weekStart: WeekStartPref = .system,
        volumeSortOrder: VolumeSortOrder = .sets,
        activeProgramId: String? = nil,
        programStartedAt: Int64 = 0,
        programStartMode: ProgramStartMode = .equivalent,
        programOneRmKg: [String: Double] = [:],
        trainingMaxKg: [String: Double] = [:],
        fiveThreeOneWeek: Int = 1,
        progressionMicroStep: Bool = false,
        lpMissDeloadThreshold: Int = 3,
        gzclT1ResetPercent: Int = 85,
        gzclStartT1Stage: Int = 0,
        gzclStartT2Stage: Int = 0,
        texasVolumePercent: Int = 90,
        doubleProgressionStrict: Bool = true,
        colors: [String: UInt32] = [:],
        plateColors: [Double: UInt32] = [:]
    ) {
        self.unit = unit
        self.theme = theme
        self.background = background
        self.defaultRestSeconds = defaultRestSeconds
        self.autoStartRest = autoStartRest
        self.keepScreenOn = keepScreenOn
        self.oneRmFormula = oneRmFormula
        self.barWeight = barWeight ?? EquipmentDefaults.bar(unit)
        self.ezBarWeight = ezBarWeight ?? EquipmentDefaults.ezBar(unit)
        self.trapBarWeight = trapBarWeight ?? EquipmentDefaults.trapBar(unit)
        self.smithBarWeight = smithBarWeight ?? EquipmentDefaults.smithBar(unit)
        self.plateLoadedBarWeight = plateLoadedBarWeight ?? EquipmentDefaults.plateLoadedBar(unit)
        self.plates = plates ?? EquipmentDefaults.plates(unit)
        self.dumbbellHandleWeight = dumbbellHandleWeight ?? EquipmentDefaults.dumbbellHandle(unit)
        self.dumbbellPlates = dumbbellPlates ?? EquipmentDefaults.dumbbellPlates(unit)
        self.dumbbellPlateLoaded = dumbbellPlateLoaded
        self.focusMode = focusMode
        self.previousFromSameWorkout = previousFromSameWorkout
        self.pinWorkoutStats = pinWorkoutStats
        self.pinFocusStats = pinFocusStats
        self.weightSteps = weightSteps ?? StepSizes.defaultWeight(unit)
        self.secondSteps = secondSteps
        self.historyCompact = historyCompact
        self.exerciseTab = exerciseTab
        self.confirmFinishWorkout = confirmFinishWorkout
        self.unifiedExerciseTimeframe = unifiedExerciseTimeframe
        self.volumeLandmarksEnabled = volumeLandmarksEnabled
        self.countSecondaryMusclesHalf = countSecondaryMusclesHalf
        self.excludedSecondaryMuscles = excludedSecondaryMuscles
        self.weekStart = weekStart
        self.volumeSortOrder = volumeSortOrder
        self.activeProgramId = activeProgramId
        self.programStartedAt = programStartedAt
        self.programStartMode = programStartMode
        self.programOneRmKg = programOneRmKg
        self.trainingMaxKg = trainingMaxKg
        self.fiveThreeOneWeek = fiveThreeOneWeek
        self.progressionMicroStep = progressionMicroStep
        self.lpMissDeloadThreshold = lpMissDeloadThreshold
        self.gzclT1ResetPercent = gzclT1ResetPercent
        self.gzclStartT1Stage = gzclStartT1Stage
        self.gzclStartT2Stage = gzclStartT2Stage
        self.texasVolumePercent = texasVolumePercent
        self.doubleProgressionStrict = doubleProgressionStrict
        self.colors = colors
        self.plateColors = plateColors
    }

enum CodingKeys: String, CodingKey {
        case unit, theme, background, defaultRestSeconds, autoStartRest, keepScreenOn, oneRmFormula, barWeight
        case ezBarWeight, trapBarWeight, smithBarWeight, plateLoadedBarWeight, plates, dumbbellHandleWeight
        case dumbbellPlates, dumbbellPlateLoaded, focusMode, previousFromSameWorkout, pinWorkoutStats
        case pinFocusStats, weightSteps, secondSteps, historyCompact, exerciseTab, confirmFinishWorkout
        case unifiedExerciseTimeframe, volumeLandmarksEnabled, countSecondaryMusclesHalf
        case excludedSecondaryMuscles, weekStart, volumeSortOrder, activeProgramId, programStartedAt
        case programStartMode, programOneRmKg, trainingMaxKg, fiveThreeOneWeek, progressionMicroStep
        case lpMissDeloadThreshold, gzclT1ResetPercent, gzclStartT1Stage, gzclStartT2Stage, texasVolumePercent
        case doubleProgressionStrict, colors, plateColors
    }

    /// A setting that is missing or has a value this version does not know gets its default; it never costs the rest of the data.
    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        self.init(unit: ((try? c.decodeIfPresent(WeightUnit.self, forKey: .unit)) ?? nil) ?? .lb)
        func read<T: Decodable>(_ key: CodingKeys, into value: inout T) {
            if let stored = (try? c.decodeIfPresent(T.self, forKey: key)) ?? nil { value = stored }
        }
        read(.theme, into: &theme)
        read(.background, into: &background)
        read(.defaultRestSeconds, into: &defaultRestSeconds)
        read(.autoStartRest, into: &autoStartRest)
        read(.keepScreenOn, into: &keepScreenOn)
        read(.oneRmFormula, into: &oneRmFormula)
        read(.barWeight, into: &barWeight)
        read(.ezBarWeight, into: &ezBarWeight)
        read(.trapBarWeight, into: &trapBarWeight)
        read(.smithBarWeight, into: &smithBarWeight)
        read(.plateLoadedBarWeight, into: &plateLoadedBarWeight)
        read(.plates, into: &plates)
        read(.dumbbellHandleWeight, into: &dumbbellHandleWeight)
        read(.dumbbellPlates, into: &dumbbellPlates)
        read(.dumbbellPlateLoaded, into: &dumbbellPlateLoaded)
        read(.focusMode, into: &focusMode)
        read(.previousFromSameWorkout, into: &previousFromSameWorkout)
        read(.pinWorkoutStats, into: &pinWorkoutStats)
        read(.pinFocusStats, into: &pinFocusStats)
        read(.weightSteps, into: &weightSteps)
        read(.secondSteps, into: &secondSteps)
        read(.historyCompact, into: &historyCompact)
        read(.exerciseTab, into: &exerciseTab)
        read(.confirmFinishWorkout, into: &confirmFinishWorkout)
        read(.unifiedExerciseTimeframe, into: &unifiedExerciseTimeframe)
        read(.volumeLandmarksEnabled, into: &volumeLandmarksEnabled)
        read(.countSecondaryMusclesHalf, into: &countSecondaryMusclesHalf)
        read(.excludedSecondaryMuscles, into: &excludedSecondaryMuscles)
        read(.weekStart, into: &weekStart)
        read(.volumeSortOrder, into: &volumeSortOrder)
        activeProgramId = (try? c.decodeIfPresent(String.self, forKey: .activeProgramId)) ?? nil
        read(.programStartedAt, into: &programStartedAt)
        read(.programStartMode, into: &programStartMode)
        read(.programOneRmKg, into: &programOneRmKg)
        read(.trainingMaxKg, into: &trainingMaxKg)
        read(.fiveThreeOneWeek, into: &fiveThreeOneWeek)
        read(.progressionMicroStep, into: &progressionMicroStep)
        read(.lpMissDeloadThreshold, into: &lpMissDeloadThreshold)
        read(.gzclT1ResetPercent, into: &gzclT1ResetPercent)
        read(.gzclStartT1Stage, into: &gzclStartT1Stage)
        read(.gzclStartT2Stage, into: &gzclStartT2Stage)
        read(.texasVolumePercent, into: &texasVolumePercent)
        read(.doubleProgressionStrict, into: &doubleProgressionStrict)
        read(.colors, into: &colors)
        read(.plateColors, into: &plateColors)
    }

    public func color(for slot: ColorSlot) -> UInt32 {
        colors[slot.rawValue] ?? slot.defaultARGB
    }

    public mutating func setColor(_ argb: UInt32, for slot: ColorSlot) {
        colors[slot.rawValue] = argb
    }

    public func isSecondaryIncluded(_ muscle: Muscle) -> Bool {
        countSecondaryMusclesHalf && !excludedSecondaryMuscles.contains(muscle.androidKey)
    }

    public func barWeightFor(_ equipment: Equipment) -> Double {
        switch equipment {
        case .ezBar: return ezBarWeight
        case .trapBar: return trapBarWeight
        case .smith: return smithBarWeight
        case .plateLoaded: return plateLoadedBarWeight
        default: return barWeight
        }
    }

    public func smallestBarIncrement() -> Double {
        let minPlate = plates.filter { $0.value >= 2 }.keys.min() ?? 2.5
        return minPlate * 2.0
    }

    public func smallestDumbbellIncrement() -> Double {
        let minPlate = dumbbellPlates.filter { $0.value >= 2 }.keys.min() ?? unit.defaultDumbbellStep
        return minPlate * 2.0
    }

    public mutating func switchUnit(to newUnit: WeightUnit) {
        guard newUnit != unit else { return }
        unit = newUnit
        barWeight = EquipmentDefaults.bar(newUnit)
        ezBarWeight = EquipmentDefaults.ezBar(newUnit)
        trapBarWeight = EquipmentDefaults.trapBar(newUnit)
        smithBarWeight = EquipmentDefaults.smithBar(newUnit)
        plateLoadedBarWeight = EquipmentDefaults.plateLoadedBar(newUnit)
        plates = EquipmentDefaults.plates(newUnit)
        dumbbellHandleWeight = EquipmentDefaults.dumbbellHandle(newUnit)
        dumbbellPlates = EquipmentDefaults.dumbbellPlates(newUnit)
        weightSteps = StepSizes.defaultWeight(newUnit)
        plateColors = [:]
    }
}

// MARK: - Formatting

public enum WeightFormatter {
    public static func format(_ value: Double) -> String {
        let rounded = (value * 100).rounded() / 100.0
        if abs(rounded - rounded.rounded()) < 1e-9 {
            return String(format: "%.0f", rounded)
        } else {
            let s = String(format: "%.2f", rounded)
            var out = s
            while out.hasSuffix("0") { out.removeLast() }
            if out.hasSuffix(".") { out.removeLast() }
            return out
        }
    }

    public static func formatKg(_ kg: Double, unit: WeightUnit) -> String {
        format(unit.fromKg(kg))
    }

    public static func formatRoundedKg(_ kg: Double, unit: WeightUnit) -> String {
        let v = (unit.fromKg(kg) * 10).rounded() / 10.0
        return "\(format(v)) \(unit.label)"
    }

    public static func formatVolume(_ kg: Double, unit: WeightUnit) -> String {
        let v = unit.fromKg(kg)
        if v >= 1_000_000 {
            return "\(format((v / 100_000).rounded() / 10.0))M \(unit.label)"
        } else if v >= 10_000 {
            return "\(format((v / 100).rounded() / 10.0))k \(unit.label)"
        } else {
            return "\(format(v.rounded())) \(unit.label)"
        }
    }

    public static func formatDuration(_ totalSeconds: Int64) -> String {
        let secs = max(0, totalSeconds)
        let h = secs / 3600
        let m = (secs % 3600) / 60
        let s = secs % 60
        if h > 0 {
            return String(format: "%d:%02d:%02d", h, m, s)
        } else {
            return String(format: "%d:%02d", m, s)
        }
    }

    public static func formatDurationShort(_ ms: Int64) -> String {
        let m = max(0, ms) / 60_000
        if m >= 60 {
            return "\(m / 60)h \(m % 60)m"
        } else {
            return "\(m)m"
        }
    }

    public static func count(_ n: Int, _ noun: String) -> String {
        "\(n) \(noun)\(n == 1 ? "" : "s")"
    }
}
