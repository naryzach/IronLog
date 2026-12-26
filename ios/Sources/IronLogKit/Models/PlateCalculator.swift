import Foundation

public struct PlateLoad: Equatable, Sendable {
    public let target: Double
    public let bar: Double
    /// Plates for ONE side, heaviest first (loaded closest to the collar).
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

    public var difference: Double { total - target }

    public var grouped: [(plate: Double, count: Int)] {
        var counts: [Double: Int] = [:]
        for p in perSide {
            counts[p, default: 0] += 1
        }
        return counts.keys.sorted(by: >).map { ($0, counts[$0]!) }
    }
}

/// Optimal DP plate calculator ported directly from Android's `PlateCalculator`.
/// Uses the fewest plates possible, breaking ties by heaviest plates first (closest to the center).
public enum PlateCalculator {
    private static let scale = 100
    private static let inf = Int.max / 2
    private static let maxCells: Int64 = 4_000_000

    public static let standardLbPlates: [Double: Int] = EquipmentDefaults.plates(.lb)
    public static let standardKgPlates: [Double: Int] = EquipmentDefaults.plates(.kg)

    /// Hundredths, the unit the solver counts in. Out-of-range input is cut off instead of crashing.
    private static func units(_ weight: Double) -> Int {
        Limits.whole((weight * Double(scale)).rounded(), max: 10_000_000)
    }

    public static func compute(target: Double, bar: Double, inventory: [Double: Int]) -> PlateLoad {
        if target <= bar + 1e-9 {
            return PlateLoad(
                target: target,
                bar: bar,
                perSide: [],
                total: bar,
                exact: abs(target - bar) < 1e-9,
                belowBar: target < bar - 1e-9
            )
        }
        let solver = Solver(inventory: inventory)
        let wantUnits = units((target - bar) / 2.0)
        let reached = solver.nearest(wantUnits)
        return PlateLoad(
            target: target,
            bar: bar,
            perSide: solver.platesFor(reached),
            total: bar + 2.0 * Double(reached) / Double(scale),
            exact: reached == wantUnits,
            belowBar: false
        )
    }

    /// The next loadable total strictly above (`direction > 0`) or below (`direction < 0`) `current`,
    /// or `nil` when nothing further can be built from `inventory`.
    public static func step(current: Double, bar: Double, inventory: [Double: Int], direction: Int) -> Double? {
        let solver = Solver(inventory: inventory)
        let curUnits = units((current - bar) / 2.0)
        if direction > 0 {
            return solver.nextAbove(curUnits).map { bar + 2.0 * Double($0) / Double(scale) }
        } else {
            if current <= bar + 1e-9 { return nil }
            return bar + 2.0 * Double(solver.nextBelow(curUnits)) / Double(scale)
        }
    }

    private final class Solver {
        private let items: [Int]
        private let maxUnits: Int
        private var best: [[Int]]?
        private var builtLimit = -1

        init(inventory: [Double: Int]) {
            var list: [Int] = []
            for (w, count) in inventory.sorted(by: { $0.key > $1.key }) {
                let units = PlateCalculator.units(w)
                if units > 0 && count >= 2 {
                    for _ in 0..<min(50, count / 2) {
                        list.append(units)
                    }
                }
            }
            self.items = list
            self.maxUnits = list.reduce(0, +)
        }

        private func build(_ limitWanted: Int) {
            let limit = max(0, min(limitWanted, maxUnits))
            if limit <= builtLimit && best != nil { return }
            if Int64(items.count) * Int64(limit + 1) > maxCells {
                best = Array(repeating: [], count: items.count + 1)
                builtLimit = -2
                return
            }
            var table = Array(repeating: Array(repeating: inf, count: limit + 1), count: items.count + 1)
            table[items.count][0] = 0
            for i in stride(from: items.count - 1, through: 0, by: -1) {
                let w = items[i]
                let nextRow = table[i + 1]
                var curRow = nextRow
                if w <= limit {
                    for s in w...limit {
                        let cand = nextRow[s - w] + 1
                        if cand < curRow[s] {
                            curRow[s] = cand
                        }
                    }
                }
                table[i] = curRow
            }
            best = table
            builtLimit = limit
        }

        private func reachable(_ s: Int) -> Bool {
            guard let row = best?[0], s >= 0 && s < row.count else { return false }
            return row[s] < inf
        }

        private func coarseSums() -> [Int] {
            var sums = [0]
            var acc = 0
            for w in items {
                acc += w
                sums.append(acc)
            }
            return sums
        }

        func nearest(_ wantUnits: Int) -> Int {
            build(wantUnits + (items.first ?? 0) * 2)
            if builtLimit == -2 {
                return coarseSums().filter { $0 <= wantUnits }.max() ?? 0
            }
            let limit = builtLimit
            if wantUnits > limit {
                for s in stride(from: limit, through: 0, by: -1) {
                    if reachable(s) { return s }
                }
                return 0
            }
            if reachable(wantUnits) { return wantUnits }
            var lower = wantUnits
            while lower > 0 && !reachable(lower) { lower -= 1 }
            var upper = wantUnits + 1
            while upper <= limit && !reachable(upper) { upper += 1 }
            let upperOk = upper <= limit
            if !upperOk || (wantUnits - lower) <= (upper - wantUnits) {
                return lower
            }
            return upper
        }

        func nextAbove(_ units: Int) -> Int? {
            build(max(0, units) + (items.first ?? 0) * 2)
            if builtLimit == -2 {
                return coarseSums().first { $0 > units }
            }
            var s = max(0, units) + 1
            while s <= builtLimit {
                if reachable(s) { return s }
                s += 1
            }
            return nil
        }

        func nextBelow(_ units: Int) -> Int {
            build(max(0, units))
            if builtLimit == -2 {
                return coarseSums().filter { $0 < units }.max() ?? 0
            }
            var s = min(units - 1, builtLimit)
            while s > 0 {
                if reachable(s) { return s }
                s -= 1
            }
            return 0
        }

        func platesFor(_ units: Int) -> [Double] {
            if units <= 0 { return [] }
            if builtLimit == -2 {
                var acc = 0
                var out: [Double] = []
                for w in items {
                    if acc + w <= units {
                        acc += w
                        out.append(Double(w) / Double(scale))
                    } else {
                        break
                    }
                }
                return out
            }
            guard let table = best else { return [] }
            var result: [Double] = []
            var s = units
            for i in items.indices {
                if s <= 0 { break }
                let w = items[i]
                if s >= w && table[i + 1][s - w] + 1 == table[i][s] {
                    result.append(Double(w) / Double(scale))
                    s -= w
                }
            }
            return result
        }
    }
}
