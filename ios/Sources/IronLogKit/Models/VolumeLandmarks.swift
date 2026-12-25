import Foundation

public struct VolumeLandmark: Equatable, Sendable {
    public let muscle: Muscle
    public let mev: Int
    public let mavLow: Int
    public let mavHigh: Int
    public let mrv: Int

    public init(muscle: Muscle, mev: Int, mavLow: Int, mavHigh: Int, mrv: Int) {
        self.muscle = muscle
        self.mev = mev
        self.mavLow = mavLow
        self.mavHigh = mavHigh
        self.mrv = mrv
    }
}

public enum VolumeZone: String, CaseIterable, Sendable {
    case belowMev = "Below MEV"
    case mevToMav = "MEV–MAV"
    case mavOptimal = "In MAV"
    case highMav = "MAV–MRV"
    case overMrv = "Over MRV"

    public var label: String { rawValue }

    public var ordinal: Int {
        switch self {
        case .belowMev: return 0
        case .mevToMav: return 1
        case .mavOptimal: return 2
        case .highMav: return 3
        case .overMrv: return 4
        }
    }
}

public enum VolumeLandmarks {
    public static let all: [Muscle: VolumeLandmark] = Dictionary(
        uniqueKeysWithValues: [
            VolumeLandmark(muscle: .chest, mev: 8, mavLow: 12, mavHigh: 20, mrv: 22),
            VolumeLandmark(muscle: .lats, mev: 8, mavLow: 14, mavHigh: 22, mrv: 25),
            VolumeLandmark(muscle: .upperBack, mev: 8, mavLow: 14, mavHigh: 22, mrv: 25),
            VolumeLandmark(muscle: .traps, mev: 4, mavLow: 10, mavHigh: 16, mrv: 22),
            VolumeLandmark(muscle: .lowerBack, mev: 2, mavLow: 4, mavHigh: 8, mrv: 12),
            VolumeLandmark(muscle: .frontDelts, mev: 4, mavLow: 6, mavHigh: 12, mrv: 16),
            VolumeLandmark(muscle: .sideDelts, mev: 8, mavLow: 16, mavHigh: 22, mrv: 26),
            VolumeLandmark(muscle: .rearDelts, mev: 6, mavLow: 12, mavHigh: 18, mrv: 24),
            VolumeLandmark(muscle: .biceps, mev: 8, mavLow: 14, mavHigh: 20, mrv: 26),
            VolumeLandmark(muscle: .triceps, mev: 6, mavLow: 10, mavHigh: 16, mrv: 20),
            VolumeLandmark(muscle: .forearms, mev: 4, mavLow: 8, mavHigh: 14, mrv: 20),
            VolumeLandmark(muscle: .abs, mev: 4, mavLow: 10, mavHigh: 16, mrv: 22),
            VolumeLandmark(muscle: .obliques, mev: 2, mavLow: 6, mavHigh: 12, mrv: 16),
            VolumeLandmark(muscle: .glutes, mev: 4, mavLow: 10, mavHigh: 16, mrv: 20),
            VolumeLandmark(muscle: .quads, mev: 8, mavLow: 12, mavHigh: 18, mrv: 22),
            VolumeLandmark(muscle: .hamstrings, mev: 6, mavLow: 10, mavHigh: 16, mrv: 20),
            VolumeLandmark(muscle: .adductors, mev: 4, mavLow: 8, mavHigh: 12, mrv: 16),
            VolumeLandmark(muscle: .abductors, mev: 4, mavLow: 8, mavHigh: 14, mrv: 18),
            VolumeLandmark(muscle: .calves, mev: 8, mavLow: 12, mavHigh: 16, mrv: 20),
        ].map { ($0.muscle, $0) }
    )

    public static func of(_ muscle: Muscle) -> VolumeLandmark {
        all[muscle]!
    }

    public static func zoneFor(weeklySets: Double, landmark: VolumeLandmark) -> VolumeZone {
        if weeklySets < Double(landmark.mev) - 1e-6 { return .belowMev }
        if weeklySets < Double(landmark.mavLow) - 1e-6 { return .mevToMav }
        if weeklySets <= Double(landmark.mavHigh) + 1e-6 { return .mavOptimal }
        if weeklySets <= Double(landmark.mrv) + 1e-6 { return .highMav }
        return .overMrv
    }

    private static func classicTier(sets: Double, target: Double) -> Int {
        if sets <= 1e-6 { return 0 }
        if sets < target * 0.4 - 1e-6 { return 1 }
        if sets < target - 1e-6 { return 2 }
        return 3
    }

    public static func sortMuscles(
        muscleSets: [Muscle: Double],
        order: VolumeSortOrder,
        useLandmarks: Bool,
        classicTarget: Double = 10.0
    ) -> [(muscle: Muscle, sets: Double)] {
        let entries = Muscle.allCases.map { ($0, muscleSets[$0] ?? 0.0) }
        switch order {
        case .sets:
            return entries.sorted { a, b in
                if abs(a.1 - b.1) > 1e-9 { return a.1 > b.1 }
                return a.0.label < b.0.label
            }
        case .group:
            return entries.sorted { a, b in
                if a.0.group.ordinal != b.0.group.ordinal { return a.0.group.ordinal < b.0.group.ordinal }
                return a.0.ordinal < b.0.ordinal
            }
        case .zone:
            return entries.sorted { a, b in
                let za = useLandmarks ? zoneFor(weeklySets: a.1, landmark: of(a.0)).ordinal : classicTier(sets: a.1, target: classicTarget)
                let zb = useLandmarks ? zoneFor(weeklySets: b.1, landmark: of(b.0)).ordinal : classicTier(sets: b.1, target: classicTarget)
                if za != zb { return za > zb }
                if abs(a.1 - b.1) > 1e-9 { return a.1 > b.1 }
                return a.0.label < b.0.label
            }
        }
    }
}
