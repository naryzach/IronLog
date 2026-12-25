import Foundation

public enum DemoOrientation: String, Codable, CaseIterable, Sendable {
    case standing = "Standing"
    case seated = "Seated"
    case lyingSupine = "Lying (on back)"
    case incline = "Incline"
    case bentOver = "Hinged / Bent-over"
    case lyingProne = "Prone / Push-up"
    case kneeling = "Kneeling / All fours"
    case hangingSupport = "Hanging / Support"
    case sideLying = "Side / Lateral"

    public var label: String { rawValue }
}

public enum DemoMovement: String, Codable, CaseIterable, Sendable {
    case press = "Press / Push"
    case rowPull = "Row / Pull"
    case flyRaise = "Fly / Raise / Abduction"
    case curl = "Curl"
    case extensionMove = "Extension / Kickback"
    case squat = "Squat / Lunge / Step"
    case hingeDeadlift = "Hinge / Deadlift / Thrust"
    case calf = "Calf / Ankle Raise"
    case core = "Core / Crunch / Hold"
    case twistChop = "Rotation / Chop / Carry"
    case olympicPower = "Olympic / Kettlebell"
    case cardio = "Cardio / Jumps / Conditioning"
    case stretch = "Stretch / Mobility"

    public var label: String { rawValue }
}

public enum DemoWeight: String, Codable, CaseIterable, Sendable {
    case barbell = "Barbell / EZ / Smith"
    case dumbbell = "Dumbbell(s)"
    case kettlebell = "Kettlebell"
    case cable = "Cable / Pulley"
    case machineLoad = "Machine / Sled"
    case bodyweight = "Bodyweight"
    case bandBallOther = "Band / Ball / Roller"

    public var label: String { rawValue }
}

public enum DemoSetup: String, Codable, CaseIterable, Sendable {
    case floorFree = "Free / Floor"
    case flatBench = "Flat Bench"
    case inclineBench = "Incline Bench"
    case preacherPad = "Preacher / Hyper Pad"
    case boxStep = "Box / Step"
    case pullDipBar = "Pull-up / Dip Bar"
    case cableHigh = "High Pulley"
    case cableLow = "Low / Mid Pulley"
    case rackSmith = "Smith Rails / Rack"
    case machineFrame = "Machine Frame / Seat"
    case cardioUnit = "Cardio Unit / Wall"

    public var label: String { rawValue }
}

public enum FigureView: String, Codable, CaseIterable, Sendable {
    case side = "Side"
    case front = "Front"
}

public struct DemoBuildSpec: Codable, Equatable, Hashable, Sendable {
    public var orientation: DemoOrientation
    public var movement: DemoMovement
    public var weight: DemoWeight
    public var setup: DemoSetup
    public var unilateral: Bool
    public var preferredView: FigureView
    public var variationKey: String?

    public init(
        orientation: DemoOrientation = .standing,
        movement: DemoMovement = .press,
        weight: DemoWeight = .barbell,
        setup: DemoSetup = .floorFree,
        unilateral: Bool = false,
        preferredView: FigureView = .side,
        variationKey: String? = nil
    ) {
        self.orientation = orientation
        self.movement = movement
        self.weight = weight
        self.setup = setup
        self.unilateral = unilateral
        self.preferredView = preferredView
        self.variationKey = variationKey
    }

    public func encode() -> String? {
        guard let data = try? JSONEncoder().encode(self) else { return nil }
        return String(data: data, encoding: .utf8)
    }

    public static func decode(_ raw: String?) -> DemoBuildSpec? {
        guard let raw = raw, !raw.isEmpty, let data = raw.data(using: .utf8) else { return nil }
        return try? JSONDecoder().decode(DemoBuildSpec.self, from: data)
    }
}

public struct DemoCatalogEntry: Identifiable, Equatable, Sendable {
    public var id: String { key }
    public let key: String
    public let title: String
    public let spec: DemoBuildSpec
}

public enum DemoBuilder {
    public static func inferSpec(for exercise: Exercise) -> DemoBuildSpec {
        if let decoded = DemoBuildSpec.decode(exercise.demoSpec) { return decoded }
        if let key = exercise.animationKey, let match = catalog.first(where: { $0.key == key }) {
            return match.spec
        }
        let lower = exercise.name.lowercased()
        let weight: DemoWeight
        switch exercise.equipment {
        case .barbell, .ezBar, .trapBar, .smith: weight = .barbell
        case .dumbbell: weight = .dumbbell
        case .kettlebell: weight = .kettlebell
        case .cable: weight = .cable
        case .machine, .plateLoaded: weight = .machineLoad
        case .bodyweight: weight = .bodyweight
        case .band, .other: weight = .bandBallOther
        }
        let movement: DemoMovement
        if lower.contains("stretch") { movement = .stretch }
        else if lower.contains("curl") { movement = .curl }
        else if lower.contains("squat") || lower.contains("lunge") || lower.contains("leg press") { movement = .squat }
        else if lower.contains("deadlift") || lower.contains("thrust") || lower.contains("bridge") { movement = .hingeDeadlift }
        else if lower.contains("row") || lower.contains("pull") || lower.contains("chin") { movement = .rowPull }
        else if lower.contains("fly") || lower.contains("raise") { movement = .flyRaise }
        else if lower.contains("calf") { movement = .calf }
        else if lower.contains("plank") || lower.contains("crunch") || lower.contains("sit-up") { movement = .core }
        else if lower.contains("extension") || lower.contains("pushdown") || lower.contains("skull") { movement = .extensionMove }
        else { movement = .press }

        let orientation: DemoOrientation
        if lower.contains("incline") { orientation = .incline }
        else if lower.contains("seated") { orientation = .seated }
        else if lower.contains("bench") || lower.contains("lying") || lower.contains("crunch") { orientation = .lyingSupine }
        else if lower.contains("plank") || lower.contains("push-up") { orientation = .lyingProne }
        else if lower.contains("pull-up") || lower.contains("chin-up") || lower.contains("hanging") || lower.contains("dip") { orientation = .hangingSupport }
        else if lower.contains("bent") || lower.contains("deadlift") || lower.contains("rdl") { orientation = .bentOver }
        else { orientation = .standing }

        let setup: DemoSetup
        if lower.contains("incline") { setup = .inclineBench }
        else if lower.contains("bench") { setup = .flatBench }
        else if lower.contains("preacher") { setup = .preacherPad }
        else if lower.contains("pull-up") || lower.contains("chin-up") || lower.contains("dip") { setup = .pullDipBar }
        else if exercise.equipment == .cable { setup = .cableHigh }
        else if exercise.equipment == .machine || exercise.equipment == .plateLoaded { setup = .machineFrame }
        else if exercise.equipment == .smith { setup = .rackSmith }
        else { setup = .floorFree }

        return DemoBuildSpec(
            orientation: orientation,
            movement: movement,
            weight: weight,
            setup: setup,
            unilateral: lower.contains("one-arm") || lower.contains("single") || lower.contains("lunge") || lower.contains("split"),
            preferredView: (lower.contains("fly") || lower.contains("lateral") || lower.contains("side")) ? .front : .side,
            variationKey: exercise.animationKey
        )
    }

    public static let catalog: [DemoCatalogEntry] = [
        DemoCatalogEntry(key: "bench_press", title: "Barbell Bench Press", spec: DemoBuildSpec(orientation: .lyingSupine, movement: .press, weight: .barbell, setup: .flatBench, variationKey: "bench_press")),
        DemoCatalogEntry(key: "incline_press", title: "Incline Press", spec: DemoBuildSpec(orientation: .incline, movement: .press, weight: .barbell, setup: .inclineBench, variationKey: "incline_press")),
        DemoCatalogEntry(key: "overhead_press", title: "Overhead Press", spec: DemoBuildSpec(orientation: .standing, movement: .press, weight: .barbell, setup: .floorFree, variationKey: "overhead_press")),
        DemoCatalogEntry(key: "squat", title: "Barbell Back Squat", spec: DemoBuildSpec(orientation: .standing, movement: .squat, weight: .barbell, setup: .rackSmith, variationKey: "squat")),
        DemoCatalogEntry(key: "deadlift", title: "Barbell Deadlift", spec: DemoBuildSpec(orientation: .bentOver, movement: .hingeDeadlift, weight: .barbell, setup: .floorFree, variationKey: "deadlift")),
        DemoCatalogEntry(key: "bent_row", title: "Barbell Bent-Over Row", spec: DemoBuildSpec(orientation: .bentOver, movement: .rowPull, weight: .barbell, setup: .floorFree, variationKey: "bent_row")),
        DemoCatalogEntry(key: "pull_up", title: "Pull-Up / Chin-Up", spec: DemoBuildSpec(orientation: .hangingSupport, movement: .rowPull, weight: .bodyweight, setup: .pullDipBar, variationKey: "pull_up")),
        DemoCatalogEntry(key: "lat_pulldown", title: "Lat Pulldown", spec: DemoBuildSpec(orientation: .seated, movement: .rowPull, weight: .cable, setup: .cableHigh, variationKey: "lat_pulldown")),
        DemoCatalogEntry(key: "biceps_curl", title: "Dumbbell Biceps Curl", spec: DemoBuildSpec(orientation: .standing, movement: .curl, weight: .dumbbell, setup: .floorFree, variationKey: "biceps_curl")),
        DemoCatalogEntry(key: "triceps_pushdown", title: "Triceps Pushdown", spec: DemoBuildSpec(orientation: .standing, movement: .extensionMove, weight: .cable, setup: .cableHigh, variationKey: "triceps_pushdown")),
        DemoCatalogEntry(key: "lateral_raise", title: "Lateral Raise", spec: DemoBuildSpec(orientation: .standing, movement: .flyRaise, weight: .dumbbell, setup: .floorFree, preferredView: .front, variationKey: "lateral_raise")),
        DemoCatalogEntry(key: "plank", title: "Front Plank", spec: DemoBuildSpec(orientation: .lyingProne, movement: .core, weight: .bodyweight, setup: .floorFree, variationKey: "plank")),
    ]
}
