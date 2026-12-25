import Foundation

public enum TimeframePreset: String, Codable, CaseIterable, Sendable {
    case all = "All time"
    case days7 = "7 days"
    case days30 = "30 days"
    case months3 = "3 months"
    case months6 = "6 months"
    case year1 = "1 year"
    case thisYear = "This year"
    case custom = "Custom"

    public var label: String { rawValue }

    public var shortLabel: String {
        switch self {
        case .all: return "All"
        case .days7: return "7d"
        case .days30: return "30d"
        case .months3: return "3m"
        case .months6: return "6m"
        case .year1: return "1y"
        case .thisYear: return "YTD"
        case .custom: return "Custom"
        }
    }
}

public struct Timeframe: Equatable, Codable, Sendable {
    public var preset: TimeframePreset
    public var customStart: Date?
    public var customEnd: Date?

    public init(preset: TimeframePreset = .all, customStart: Date? = nil, customEnd: Date? = nil) {
        self.preset = preset
        self.customStart = customStart
        self.customEnd = customEnd
    }

    public var isAll: Bool { preset == .all }

    public func range(today: Date = Date(), calendar: Calendar = .current) -> (from: Date?, to: Date?) {
        let dayStart = calendar.startOfDay(for: today)
        switch preset {
        case .all:
            return (nil, nil)
        case .days7:
            return (calendar.date(byAdding: .day, value: -6, to: dayStart), dayStart)
        case .days30:
            return (calendar.date(byAdding: .day, value: -29, to: dayStart), dayStart)
        case .months3:
            let m = calendar.date(byAdding: .month, value: -3, to: dayStart) ?? dayStart
            return (calendar.date(byAdding: .day, value: 1, to: m), dayStart)
        case .months6:
            let m = calendar.date(byAdding: .month, value: -6, to: dayStart) ?? dayStart
            return (calendar.date(byAdding: .day, value: 1, to: m), dayStart)
        case .year1:
            let y = calendar.date(byAdding: .year, value: -1, to: dayStart) ?? dayStart
            return (calendar.date(byAdding: .day, value: 1, to: y), dayStart)
        case .thisYear:
            var comps = calendar.dateComponents([.year], from: dayStart)
            comps.month = 1
            comps.day = 1
            return (calendar.date(from: comps), dayStart)
        case .custom:
            let a = customStart.map { calendar.startOfDay(for: $0) }
            let b = customEnd.map { calendar.startOfDay(for: $0) }
            if let a = a, let b = b, b < a {
                return (b, a)
            }
            return (a, b)
        }
    }

    public func contains(_ date: Date, today: Date = Date(), calendar: Calendar = .current) -> Bool {
        let d = calendar.startOfDay(for: date)
        let (from, to) = range(today: today, calendar: calendar)
        if let from = from, d < from { return false }
        if let to = to, d > to { return false }
        return true
    }
}

/// Computes normalized X fractions `[0...1]` for chart points with proportional date spacing
/// (and slight horizontal offset for multiple sessions on the same calendar day), matching Android's `LineChart`.
public enum ChartSpacing {
    public static func xFractions(dates: [Date?], calendar: Calendar = .current) -> [Double] {
        guard !dates.isEmpty else { return [] }
        if dates.count == 1 { return [0.5] }
        let lastIndex = Double(dates.count - 1)
        if dates.contains(where: { $0 == nil }) {
            return (0..<dates.count).map { Double($0) / lastIndex }
        }
        let dayIndices = dates.compactMap { $0 }.map { date -> Int in
            let start = calendar.startOfDay(for: date)
            return Int((start.timeIntervalSince1970 / 86_400.0).rounded())
        }
        var countsOnDay: [Int: Int] = [:]
        for d in dayIndices { countsOnDay[d, default: 0] += 1 }
        var seenOnDay: [Int: Int] = [:]
        let adjusted: [Double] = dayIndices.map { d in
            let total = countsOnDay[d] ?? 1
            let seen = seenOnDay[d] ?? 0
            seenOnDay[d] = seen + 1
            if total > 1 {
                return Double(d) + (Double(seen) / Double(total)) * 0.5
            } else {
                return Double(d)
            }
        }
        guard let minDay = adjusted.min(), let maxDay = adjusted.max() else {
            return (0..<dates.count).map { Double($0) / lastIndex }
        }
        let span = maxDay - minDay
        if span <= 0.0 {
            return (0..<dates.count).map { Double($0) / lastIndex }
        }
        return adjusted.map { min(1.0, max(0.0, ($0 - minDay) / span)) }
    }

    public static func niceCeil(_ value: Double) -> Double {
        if value <= 0 { return 1.0 }
        let exp = floor(log10(value))
        let base = pow(10.0, exp)
        let f = value / base
        let nice: Double
        if f <= 1 { nice = 1.0 }
        else if f <= 2 { nice = 2.0 }
        else if f <= 2.5 { nice = 2.5 }
        else if f <= 5 { nice = 5.0 }
        else { nice = 10.0 }
        return nice * base
    }
}
