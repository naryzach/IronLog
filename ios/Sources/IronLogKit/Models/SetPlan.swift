import Foundation

public enum PercentBase: String, Codable, CaseIterable, Sendable {
    case oneRm = ""
    case trainingMax = "TM"
    case workingWeight = "TW"

    public var code: String { rawValue }

    public var label: String {
        switch self {
        case .oneRm: return "1RM"
        case .trainingMax: return "TM"
        case .workingWeight: return "Train Wt"
        }
    }

    public static func fromCode(_ raw: String) -> PercentBase {
        switch raw.trimmingCharacters(in: .whitespacesAndNewlines).uppercased() {
        case "TM", "TRAINING_MAX": return .trainingMax
        case "TW", "WORKING", "WORKING_WEIGHT", "TRAINING", "TRAINING_WEIGHT": return .workingWeight
        default: return .oneRm
        }
    }
}

public struct PlannedSet: Codable, Equatable, Hashable, Sendable {
    public var type: SetType
    public var weightKg: Double?
    public var reps: Int?
    public var oneRmPercent: Double?
    public var referenceOneRmKg: Double?
    public var percentBase: PercentBase
    public var isTrainingWeight: Bool

    public init(
        type: SetType = .normal,
        weightKg: Double? = nil,
        reps: Int? = nil,
        oneRmPercent: Double? = nil,
        referenceOneRmKg: Double? = nil,
        percentBase: PercentBase = .oneRm,
        isTrainingWeight: Bool = false
    ) {
        self.type = type
        self.weightKg = weightKg
        self.reps = reps
        self.oneRmPercent = oneRmPercent
        self.referenceOneRmKg = referenceOneRmKg
        self.percentBase = percentBase
        self.isTrainingWeight = isTrainingWeight
    }
}

public struct SetSeed: Equatable, Sendable {
    public var type: SetType
    public var weightKg: Double
    public var reps: Int
    public var isTrainingWeight: Bool
    public var trainingWeightPercent: Double?
    public var trainingMaxPercent: Double?

    public init(
        type: SetType = .normal,
        weightKg: Double = 0.0,
        reps: Int = 0,
        isTrainingWeight: Bool = false,
        trainingWeightPercent: Double? = nil,
        trainingMaxPercent: Double? = nil
    ) {
        self.type = type
        self.weightKg = weightKg
        self.reps = reps
        self.isTrainingWeight = isTrainingWeight
        self.trainingWeightPercent = trainingWeightPercent
        self.trainingMaxPercent = trainingMaxPercent
    }
}

/// Detailed routine set encoding/decoding (`type:weightOrPercent:reps` separated by `;`).
public enum SetPlan {
    private static func code(_ t: SetType) -> String {
        switch t {
        case .normal: return "N"
        case .warmup: return "W"
        case .drop: return "D"
        case .failure: return "F"
        }
    }

    private static func type(_ c: String) -> SetType {
        switch c.trimmingCharacters(in: .whitespacesAndNewlines).uppercased() {
        case "W": return .warmup
        case "D": return .drop
        case "F": return .failure
        default: return .normal
        }
    }

    private static func formatNumber(_ value: Double) -> String {
        if abs(value - value.rounded()) < 1e-9 {
            return String(Int64(value.rounded()))
        }
        var s = String(format: "%.4f", value)
        while s.hasSuffix("0") { s.removeLast() }
        if s.hasSuffix(".") { s.removeLast() }
        return s
    }

    public static func encode(_ sets: [PlannedSet]) -> String {
        sets.map { s in
            let w: String
            if s.isTrainingWeight {
                if let kg = s.weightKg, kg > 0 {
                    w = "TW@\(formatNumber(kg))"
                } else {
                    w = "TW"
                }
            } else if let pct = s.oneRmPercent, pct > 0 {
                let pctPart = "\(formatNumber(pct))%\(s.percentBase.code)"
                let refPart = (s.referenceOneRmKg ?? 0) > 0 ? "@\(formatNumber(s.referenceOneRmKg!))" : ""
                w = "\(pctPart)\(refPart)"
            } else if let kg = s.weightKg {
                w = formatNumber(kg)
            } else {
                w = ""
            }
            let r = s.reps.map(String.init) ?? ""
            return "\(code(s.type)):\(w):\(r)"
        }.joined(separator: ";")
    }

    public static func decode(_ text: String?) -> [PlannedSet]? {
        guard let text = text?.trimmingCharacters(in: .whitespacesAndNewlines), !text.isEmpty else { return nil }
        let parts = text.split(separator: ";").map(String.init).filter { !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
        guard !parts.isEmpty else { return nil }

        let sets: [PlannedSet] = parts.map { part in
            let bits = part.split(separator: ":", omittingEmptySubsequences: false).map(String.init)
            let weightBit = bits.count > 1 ? bits[1].trimmingCharacters(in: .whitespacesAndNewlines) : ""
            var weightKg: Double? = nil
            var oneRmPercent: Double? = nil
            var referenceOneRmKg: Double? = nil
            var percentBase: PercentBase = .oneRm
            var isTrainingWeight = false

            if !weightBit.isEmpty {
                if let pctIdx = weightBit.firstIndex(of: "%") {
                    let numPart = String(weightBit[..<pctIdx])
                    if let pct = Double(numPart), pct > 0 {
                        oneRmPercent = pct
                        let rest = String(weightBit[weightBit.index(after: pctIdx)...])
                        if let atIdx = rest.firstIndex(of: "@") {
                            let basePart = String(rest[..<atIdx])
                            percentBase = PercentBase.fromCode(basePart)
                            if let ref = Double(String(rest[rest.index(after: atIdx)...])), ref > 0 {
                                referenceOneRmKg = ref
                            }
                        } else {
                            percentBase = PercentBase.fromCode(rest)
                        }
                    }
                } else if weightBit.uppercased() == "TW" || weightBit.uppercased().hasPrefix("TW@") {
                    isTrainingWeight = true
                    percentBase = .workingWeight
                    if let atIdx = weightBit.firstIndex(of: "@") {
                        if let w = Double(String(weightBit[weightBit.index(after: atIdx)...])), w > 0 {
                            weightKg = w
                        }
                    }
                } else if let w = Double(weightBit), w > 0 {
                    weightKg = w
                }
            }

            let repsVal: Int? = bits.count > 2 ? Int(bits[2].trimmingCharacters(in: .whitespacesAndNewlines)).flatMap { $0 > 0 ? $0 : nil } : nil
            return PlannedSet(
                type: type(bits.first ?? "N"),
                weightKg: weightKg,
                reps: repsVal,
                oneRmPercent: oneRmPercent,
                referenceOneRmKg: referenceOneRmKg,
                percentBase: percentBase,
                isTrainingWeight: isTrainingWeight
            )
        }
        return sets.isEmpty ? nil : sets
    }

    public static func workingSets(_ sets: [PlannedSet]) -> Int {
        sets.filter { $0.type != .warmup }.count
    }

    public static func repsRange(_ sets: [PlannedSet]) -> ClosedRange<Int>? {
        let reps = sets.filter { $0.type != .warmup }.compactMap(\.reps)
        guard let lo = reps.min(), let hi = reps.max() else { return nil }
        return lo...hi
    }
}

/// Resolves starting sets for newly added or routine-started exercises, plus `%TW` and `%TM` dynamic syncing.
public enum SetStructure {
    private static let defaultWorkingReps = 5

    public static func fromPrevious(_ previous: [WorkoutSet], max: Int = 12) -> [SetSeed] {
        let seeds = previous.prefix(max).map { SetSeed(type: $0.type) }
        return seeds.isEmpty ? [SetSeed()] : seeds
    }

    public static func deriveTrainingMaxKg(
        oneRmKg: Double,
        equipment: Equipment?,
        settings: AppSettings
    ) -> Double {
        resolvePercentWeightKg(oneRmKg: oneRmKg, percent: 90.0, equipment: equipment, settings: settings)
    }

    public static func deriveWorkingWeightKg(
        oneRmKg: Double,
        plan: [PlannedSet]?,
        equipment: Equipment?,
        settings: AppSettings
    ) -> Double {
        guard oneRmKg > 0 else { return 0 }
        let targetReps = (plan ?? [])
            .filter { $0.type != .warmup }
            .compactMap(\.reps)
            .first(where: { $0 > 0 }) ?? defaultWorkingReps
        let estimated = OneRepMax.weightForReps(oneRepMax: oneRmKg, reps: targetReps, formula: settings.oneRmFormula)
        return resolvePercentWeightKg(oneRmKg: estimated, percent: 100.0, equipment: equipment, settings: settings)
    }

    public static func resolvePercentWeightKg(
        oneRmKg: Double,
        percent: Double,
        equipment: Equipment?,
        settings: AppSettings
    ) -> Double {
        guard oneRmKg > 0 && percent > 0 else { return 0 }
        let unit = settings.unit
        let rawDisplay = unit.fromKg(oneRmKg * (percent / 100.0))
        let roundedDisplay: Double
        if equipment == nil || equipment?.isBarLoaded == true {
            let barDisplay = settings.barWeightFor(equipment ?? .barbell)
            let inc = settings.smallestBarIncrement()
            let step = inc > 0 ? inc : (unit == .kg ? 2.5 : 5.0)
            roundedDisplay = max(barDisplay, (rawDisplay / step).rounded() * step)
        } else if equipment == .dumbbell {
            let inc = settings.smallestDumbbellIncrement()
            let step = inc > 0 ? inc : unit.defaultDumbbellStep
            roundedDisplay = max(step, (rawDisplay / step).rounded() * step)
        } else {
            let step = unit == .kg ? 2.5 : 5.0
            roundedDisplay = max(step, (rawDisplay / step).rounded() * step)
        }
        return unit.toKg(roundedDisplay)
    }

    public static func forRoutine(
        plan: [PlannedSet]?,
        targetSets: Int,
        previous: [WorkoutSet],
        autoOneRmKg: Double = 0.0,
        autoTrainingMaxKg: Double = 0.0,
        autoWorkingWeightKg: Double = 0.0,
        equipment: Equipment? = nil,
        settings: AppSettings? = nil
    ) -> [SetSeed] {
        if let plan = plan {
            let twAnchor = plan.first { $0.isTrainingWeight }
            let twSeedKg = (twAnchor?.weightKg ?? 0) > 0 ? twAnchor!.weightKg! : 0.0
            return plan.map { s in
                if s.isTrainingWeight {
                    return SetSeed(type: s.type, weightKg: twSeedKg, reps: s.reps ?? 0, isTrainingWeight: true)
                } else if let pct = s.oneRmPercent {
                    let isTwDynamic = s.percentBase == .workingWeight && twAnchor != nil && (s.referenceOneRmKg ?? 0) <= 0
                    let baseWeightKg: Double
                    if isTwDynamic {
                        baseWeightKg = twSeedKg
                    } else if let ref = s.referenceOneRmKg, ref > 0 {
                        baseWeightKg = ref
                    } else if s.percentBase == .trainingMax {
                        baseWeightKg = autoTrainingMaxKg
                    } else if s.percentBase == .workingWeight {
                        baseWeightKg = autoWorkingWeightKg
                    } else {
                        baseWeightKg = autoOneRmKg
                    }
                    let kg: Double
                    if baseWeightKg <= 0 {
                        kg = 0
                    } else if let settings = settings {
                        kg = resolvePercentWeightKg(oneRmKg: baseWeightKg, percent: pct, equipment: equipment, settings: settings)
                    } else {
                        kg = baseWeightKg * (pct / 100.0)
                    }
                    return SetSeed(
                        type: s.type,
                        weightKg: kg,
                        reps: s.reps ?? 0,
                        trainingWeightPercent: isTwDynamic ? pct : nil,
                        trainingMaxPercent: s.percentBase == .trainingMax ? pct : nil
                    )
                } else {
                    return SetSeed(type: s.type, weightKg: s.weightKg ?? 0.0, reps: s.reps ?? 0)
                }
            }
        }

        let warmups = min(5, previous.filter { $0.type == .warmup }.count)
        let workingTypes = previous.filter { $0.type != .warmup }.map(\.type)
        var out = Array(repeating: SetSeed(type: .warmup), count: warmups)
        for i in 0..<max(1, targetSets) {
            let t = i < workingTypes.count ? workingTypes[i] : .normal
            out.append(SetSeed(type: t))
        }
        return out
    }

    public static func syncFromTrainingWeight(
        sets: [WorkoutSet],
        trainingWeightKg: Double,
        equipment: Equipment?,
        settings: AppSettings
    ) -> [WorkoutSet] {
        sets.map { s in
            guard !s.isTrainingWeight, !s.completed, let pct = s.trainingWeightPercent, pct > 0 else { return s }
            var copy = s
            copy.weightKg = trainingWeightKg > 0
                ? resolvePercentWeightKg(oneRmKg: trainingWeightKg, percent: pct, equipment: equipment, settings: settings)
                : 0.0
            return copy
        }
    }

    public static func syncFromTrainingMax(
        sets: [WorkoutSet],
        trainingMaxKg: Double,
        equipment: Equipment?,
        settings: AppSettings
    ) -> [WorkoutSet] {
        sets.map { s in
            guard !s.completed, let pct = s.trainingMaxPercent, pct > 0 else { return s }
            var copy = s
            copy.weightKg = trainingMaxKg > 0
                ? resolvePercentWeightKg(oneRmKg: trainingMaxKg, percent: pct, equipment: equipment, settings: settings)
                : 0.0
            return copy
        }
    }
}

/// Ghost placeholder & auto-adoption logic (mirrors Android's `SetFill`).
public enum SetFill {
    public static func isBlank(_ set: WorkoutSet) -> Bool {
        set.weightKg == 0.0 && set.reps == 0 && set.durationSec == 0
    }

    private static func hasData(_ set: WorkoutSet) -> Bool {
        set.weightKg > 0.0 || set.reps > 0 || set.durationSec > 0
    }

    public static func previousSet(index: Int, sets: [WorkoutSet], previous: [WorkoutSet]) -> WorkoutSet? {
        guard sets.indices.contains(index) else { return nil }
        let mine = sets[index]
        if mine.type == .warmup {
            let warmupIdx = sets.prefix(index).filter { $0.type == .warmup }.count
            let prevWarmups = previous.filter { $0.type == .warmup }
            return prevWarmups.indices.contains(warmupIdx) ? prevWarmups[warmupIdx] : nil
        } else {
            let workIdx = sets.prefix(index).filter { $0.type != .warmup }.count
            let prevWorking = previous.filter { $0.type != .warmup }
            return prevWorking.indices.contains(workIdx) ? prevWorking[workIdx] : nil
        }
    }

    public static func placeholder(index: Int, sets: [WorkoutSet], previous: [WorkoutSet]) -> WorkoutSet? {
        guard sets.indices.contains(index) else { return nil }
        let mine = sets[index]
        if let exact = previousSet(index: index, sets: sets, previous: previous) {
            return exact
        }
        if mine.type == .warmup {
            return sets.prefix(index).last(where: { hasData($0) && $0.type == .warmup })
        } else {
            let prevWorking = previous.filter { $0.type != .warmup }
            if mine.type == .drop, let d = prevWorking.last(where: { $0.type == .drop }) {
                return d
            }
            if mine.type == .failure, let f = prevWorking.last(where: { $0.type == .failure }) {
                return f
            }
            return prevWorking.last ?? sets.prefix(index).last(where: { hasData($0) && $0.type != .warmup })
        }
    }

    public static func take(set: WorkoutSet, from: WorkoutSet, track: TrackType?) -> WorkoutSet {
        var copy = set
        if track == .duration {
            copy.durationSec = from.durationSec
        } else {
            copy.weightKg = from.weightKg
            copy.reps = from.reps
        }
        return copy
    }

    public static func fill(set: WorkoutSet, placeholder: WorkoutSet?, track: TrackType?) -> WorkoutSet {
        guard let placeholder = placeholder else { return set }
        var copy = set
        if track == .duration {
            if copy.durationSec == 0 { copy.durationSec = placeholder.durationSec }
        } else {
            if copy.reps == 0 { copy.reps = placeholder.reps }
            if copy.weightKg == 0.0 { copy.weightKg = placeholder.weightKg }
        }
        return copy
    }
}
