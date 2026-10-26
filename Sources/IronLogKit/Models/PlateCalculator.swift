import Foundation

public struct PlateLoad: Equatable, Sendable {
    public let target: Double
    public let bar: Double
    public let perSide: [Double]
    public let total: Double
    public let exact: Bool
    public let belowBar: Bool

    public init(target: Double, bar: Double, perSide: [Double], total: Double, exact: Bool, belowBar: Bool) {
        self.target = target
        self.bar = bar
        self.perSide = perSide
        self.total = total
        self.exact = exact
        self.belowBar = belowBar
    }

    public var grouped: [(plate: Double, count: Int)] {
        var counts: [Double: Int] = [:]
        for p in perSide {
            counts[p, default: 0] += 1
        }
        return counts.keys.sorted(by: >).map { ($0, counts[$0]!) }
    }
}

public enum PlateCalculator {
    public static let standardLbPlates: [Double: Int] = [
        45.0: 6,
        35.0: 2,
        25.0: 4,
        10.0: 6,
        5.0: 4,
        2.5: 4
    ]

    public static let standardKgPlates: [Double: Int] = [
        25.0: 6,
        20.0: 4,
        15.0: 2,
        10.0: 4,
        5.0: 4,
        2.5: 4,
        1.25: 4
    ]

    public static func compute(target: Double, bar: Double, inventory: [Double: Int]) -> PlateLoad {
        if target <= bar + 1e-6 {
            return PlateLoad(target: target, bar: bar, perSide: [], total: bar, exact: abs(target - bar) < 1e-6, belowBar: target < bar - 1e-6)
        }

        var remainingPerSide = (target - bar) / 2.0
        var chosen: [Double] = []

        // Sort plates largest to smallest
        let sortedPlates = inventory.keys.sorted(by: >)

        for plate in sortedPlates {
            let availablePairs = (inventory[plate] ?? 0) / 2
            var used = 0
            while used < availablePairs && remainingPerSide >= plate - 1e-6 {
                chosen.append(plate)
                remainingPerSide -= plate
                used += 1
            }
        }

        let actualTotal = bar + (chosen.reduce(0.0, +) * 2.0)
        let isExact = abs(actualTotal - target) < 1e-4

        return PlateLoad(
            target: target,
            bar: bar,
            perSide: chosen,
            total: actualTotal,
            exact: isExact,
            belowBar: false
        )
    }
}
