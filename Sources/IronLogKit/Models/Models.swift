import Foundation

public enum MuscleGroup: String, Codable, CaseIterable, Sendable {
    case chest = "Chest"
    case back = "Back"
    case shoulders = "Shoulders"
    case arms = "Arms"
    case core = "Core"
    case legs = "Legs"

    public var label: String { rawValue }
}

public enum Muscle: String, Codable, CaseIterable, Sendable {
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

public enum Equipment: String, Codable, CaseIterable, Sendable {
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

    public var isBarLoaded: Bool {
        self == .barbell || self == .ezBar || self == .trapBar || self == .smith || self == .plateLoaded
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
}

public struct Exercise: Codable, Identifiable, Equatable, Hashable, Sendable {
    public var id: String
    public var name: String
    public var equipment: Equipment
    public var trackType: TrackType
    public var primaryMuscles: [Muscle]
    public var secondaryMuscles: [Muscle]
    public var instructions: String
    public var tips: String
    public var isFavorite: Bool
    public var isArchived: Bool

    public init(
        id: String = UUID().uuidString,
        name: String,
        equipment: Equipment,
        trackType: TrackType = .weightReps,
        primaryMuscles: [Muscle] = [],
        secondaryMuscles: [Muscle] = [],
        instructions: String = "",
        tips: String = "",
        isFavorite: Bool = false,
        isArchived: Bool = false
    ) {
        self.id = id
        self.name = name
        self.equipment = equipment
        self.trackType = trackType
        self.primaryMuscles = primaryMuscles
        self.secondaryMuscles = secondaryMuscles
        self.instructions = instructions
        self.tips = tips
        self.isFavorite = isFavorite
        self.isArchived = isArchived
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

    public init(
        id: String = UUID().uuidString,
        position: Int,
        weightKg: Double = 0.0,
        reps: Int = 0,
        durationSec: Int = 0,
        rpe: Double? = nil,
        type: SetType = .normal,
        completed: Bool = false,
        completedAt: Int64? = nil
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
    }
}

public struct WorkoutExercise: Codable, Identifiable, Equatable, Hashable, Sendable {
    public var id: String
    public var exerciseId: String
    public var position: Int
    public var notes: String
    public var restSeconds: Int?
    public var sets: [WorkoutSet]

    public init(
        id: String = UUID().uuidString,
        exerciseId: String,
        position: Int,
        notes: String = "",
        restSeconds: Int? = 90,
        sets: [WorkoutSet] = []
    ) {
        self.id = id
        self.exerciseId = exerciseId
        self.position = position
        self.notes = notes
        self.restSeconds = restSeconds
        self.sets = sets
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

    public var durationSeconds: Int64 {
        let end = finishedAt ?? Int64(Date().timeIntervalSince1970 * 1000)
        return max(0, (end - startedAt) / 1000)
    }

    public var totalVolumeKg: Double {
        exercises.reduce(0.0) { sum, ex in
            sum + ex.sets.filter { $0.completed }.reduce(0.0) { sSum, s in
                sSum + (s.weightKg * Double(max(1, s.reps)))
            }
        }
    }
}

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
    public var restSeconds: Int?
    public var targetSets: [RoutineSet]

    public init(
        id: String = UUID().uuidString,
        exerciseId: String,
        position: Int,
        restSeconds: Int? = 90,
        targetSets: [RoutineSet] = []
    ) {
        self.id = id
        self.exerciseId = exerciseId
        self.position = position
        self.restSeconds = restSeconds
        self.targetSets = targetSets
    }
}

public struct Routine: Codable, Identifiable, Equatable, Hashable, Sendable {
    public var id: String
    public var name: String
    public var notes: String
    public var exercises: [RoutineExercise]

    public init(
        id: String = UUID().uuidString,
        name: String,
        notes: String = "",
        exercises: [RoutineExercise] = []
    ) {
        self.id = id
        self.name = name
        self.notes = notes
        self.exercises = exercises
    }
}

public enum WeightFormatter {
    public static func format(_ value: Double) -> String {
        let rounded = (value * 100).rounded() / 100.0
        if rounded.truncatingRemainder(dividingBy: 1) == 0 {
            return String(format: "%.0f", rounded)
        } else {
            return String(format: "%.1f", rounded)
        }
    }

    public static func formatKg(_ kg: Double, unit: WeightUnit) -> String {
        return format(unit.fromKg(kg))
    }

    public static func formatDuration(_ totalSeconds: Int64) -> String {
        let h = totalSeconds / 3600
        let m = (totalSeconds % 3600) / 60
        let s = totalSeconds % 60
        if h > 0 {
            return String(format: "%d:%02d:%02d", h, m, s)
        } else {
            return String(format: "%d:%02d", m, s)
        }
    }
}
