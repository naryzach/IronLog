import Foundation

/// Step sizes cycled by tapping the step pill under Focus Mode's +/- buttons.
public enum StepSizes {
    public static let maxSteps = 3
    public static let maxWeightStep = 100.0
    public static let maxSecondsStep = 600

    public static func defaultWeight(_ unit: WeightUnit) -> [Double] {
        unit == .lb ? [5.0, 2.5, 1.0] : [2.5, 1.25, 0.5]
    }

    public static let defaultSeconds: [Int] = [5, 1]

    public static func cleanWeight(_ values: [Double?], unit: WeightUnit) -> [Double] {
        var seen: [Double] = []
        for raw in values {
            guard let v = raw else { continue }
            let rounded = (v * 100.0).rounded() / 100.0
            guard rounded > 0.0 && rounded <= maxWeightStep else { continue }
            if !seen.contains(where: { abs($0 - rounded) < 1e-9 }) {
                seen.append(rounded)
                if seen.count == maxSteps { break }
            }
        }
        return seen.isEmpty ? defaultWeight(unit) : seen
    }

    public static func cleanSeconds(_ values: [Int?]) -> [Int] {
        var seen: [Int] = []
        for raw in values {
            guard let v = raw, v >= 1 && v <= maxSecondsStep else { continue }
            if !seen.contains(v) {
                seen.append(v)
                if seen.count == maxSteps { break }
            }
        }
        return seen.isEmpty ? defaultSeconds : seen
    }

    public static func encodeWeight(_ steps: [Double]) -> String {
        steps.map { label($0) }.joined(separator: ";")
    }

    public static func decodeWeight(_ text: String) -> [Double] {
        var seen: [Double] = []
        for part in text.split(separator: ";") {
            guard let v = Double(part.trimmingCharacters(in: .whitespacesAndNewlines)),
                  v > 0.0 && v <= maxWeightStep else { continue }
            let rounded = (v * 100.0).rounded() / 100.0
            if !seen.contains(where: { abs($0 - rounded) < 1e-9 }) {
                seen.append(rounded)
                if seen.count == maxSteps { break }
            }
        }
        return seen
    }

    public static func encodeSeconds(_ steps: [Int]) -> String {
        steps.map(String.init).joined(separator: ";")
    }

    public static func decodeSeconds(_ text: String) -> [Int] {
        var seen: [Int] = []
        for part in text.split(separator: ";") {
            guard let v = Int(part.trimmingCharacters(in: .whitespacesAndNewlines)),
                  v >= 1 && v <= maxSecondsStep else { continue }
            if !seen.contains(v) {
                seen.append(v)
                if seen.count == maxSteps { break }
            }
        }
        return seen
    }

    public static func label(_ step: Double) -> String {
        WeightFormatter.format(step)
    }

    public static func next(index: Int, size: Int) -> Int {
        size <= 0 ? 0 : (index + 1) % size
    }
}
