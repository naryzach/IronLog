import Foundation

public enum OneRmFormula: String, Codable, CaseIterable, Sendable {
    case epley = "Epley"
    case brzycki = "Brzycki"
    case lombardi = "Lombardi"
    case mayhew = "Mayhew"
    case oconner = "O'Conner"
    case wathan = "Wathan"

    public var label: String { rawValue }
    public var formulaText: String {
        switch self {
        case .epley: return "w × (1 + r / 30)"
        case .brzycki: return "w × 36 / (37 − r)"
        case .lombardi: return "w × r^0.10"
        case .mayhew: return "100 × w / (52.2 + 41.9 × e^(−0.055r))"
        case .oconner: return "w × (1 + r / 40)"
        case .wathan: return "100 × w / (48.8 + 53.8 × e^(−0.075r))"
        }
    }
}

public enum OneRepMax {
    public static let maxReliableReps = 15

    public static func epley(weight: Double, reps: Int) -> Double {
        reps <= 1 ? weight : weight * (1.0 + Double(reps) / 30.0)
    }

    public static func brzycki(weight: Double, reps: Int) -> Double {
        if reps <= 1 { return weight }
        let clamped = min(36, reps)
        return weight * 36.0 / (37.0 - Double(clamped))
    }

    public static func lombardi(weight: Double, reps: Int) -> Double {
        reps <= 1 ? weight : weight * pow(Double(reps), 0.10)
    }

    public static func mayhew(weight: Double, reps: Int) -> Double {
        reps <= 1 ? weight : 100.0 * weight / (52.2 + 41.9 * exp(-0.055 * Double(reps)))
    }

    public static func oconner(weight: Double, reps: Int) -> Double {
        reps <= 1 ? weight : weight * (1.0 + Double(reps) / 40.0)
    }

    public static func wathan(weight: Double, reps: Int) -> Double {
        reps <= 1 ? weight : 100.0 * weight / (48.8 + 53.8 * exp(-0.075 * Double(reps)))
    }

    public static func calculate(weight: Double, reps: Int, formula: OneRmFormula = .epley) -> Double {
        switch formula {
        case .epley: return epley(weight: weight, reps: reps)
        case .brzycki: return brzycki(weight: weight, reps: reps)
        case .lombardi: return lombardi(weight: weight, reps: reps)
        case .mayhew: return mayhew(weight: weight, reps: reps)
        case .oconner: return oconner(weight: weight, reps: reps)
        case .wathan: return wathan(weight: weight, reps: reps)
        }
    }

    public static func estimate(weight: Double, reps: Int, formula: OneRmFormula = .epley) -> Double? {
        guard weight > 0 && reps >= 1 && reps <= maxReliableReps else { return nil }
        return calculate(weight: weight, reps: reps, formula: formula)
    }

    public static func weightForReps(oneRepMax: Double, reps: Int, formula: OneRmFormula = .epley) -> Double {
        guard reps > 1 else { return oneRepMax }
        switch formula {
        case .epley:
            return oneRepMax / (1.0 + Double(reps) / 30.0)
        case .brzycki:
            let clamped = min(36, reps)
            return oneRepMax * (37.0 - Double(clamped)) / 36.0
        case .lombardi:
            return oneRepMax / pow(Double(reps), 0.10)
        case .mayhew:
            return oneRepMax * (52.2 + 41.9 * exp(-0.055 * Double(reps))) / 100.0
        case .oconner:
            return oneRepMax / (1.0 + Double(reps) / 40.0)
        case .wathan:
            return oneRepMax * (48.8 + 53.8 * exp(-0.075 * Double(reps))) / 100.0
        }
    }
}
