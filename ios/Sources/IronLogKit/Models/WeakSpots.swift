import Foundation

public struct WeakSpotSuggestion: Sendable {
    public let targetMuscles: [(muscle: Muscle, sets: Double)]
    public let exercises: [(muscle: Muscle, exercise: Exercise)]

    public init(
        targetMuscles: [(muscle: Muscle, sets: Double)],
        exercises: [(muscle: Muscle, exercise: Exercise)]
    ) {
        self.targetMuscles = targetMuscles
        self.exercises = exercises
    }
}

/// Smart weak-spot routine generator (mirrors Android's `WeakSpots`).
public enum WeakSpots {
    public static let maxMuscles = 5

    public static func suggest(
        muscleSets: [Muscle: Double],
        exercises: [Exercise],
        loggedCounts: [String: Int],
        target: Double
    ) -> WeakSpotSuggestion {
        let allRankedAsc = Muscle.allCases
            .map { ($0, muscleSets[$0] ?? 0.0) }
            .sorted { a, b in
                if abs(a.1 - b.1) > 1e-9 { return a.1 < b.1 }
                return a.0.ordinal < b.0.ordinal
            }

        let under = allRankedAsc.filter { $0.1 < target * 0.75 }.prefix(maxMuscles)
        let weakMuscles: [(Muscle, Double)] = under.isEmpty ? Array(allRankedAsc.prefix(maxMuscles)) : Array(under)
        let weakSet = Set(weakMuscles.map(\.0))
        let available = exercises.filter { !$0.isArchived }
        var chosenIds = Set<String>()
        var chosen: [(Muscle, Exercise)] = []

        for (muscle, _) in weakMuscles {
            let candidates = available.filter { !chosenIds.contains($0.id) && $0.primaryMuscles.contains(muscle) }
            let best = candidates.max { a, b in
                let sa = score(a, muscle: muscle, weakSet: weakSet, loggedCounts: loggedCounts)
                let sb = score(b, muscle: muscle, weakSet: weakSet, loggedCounts: loggedCounts)
                if sa != sb { return sa < sb }
                return a.name > b.name // alphabetical wins ties
            }
            if let best = best {
                chosenIds.insert(best.id)
                chosen.append((muscle, best))
            }
        }
        return WeakSpotSuggestion(targetMuscles: weakMuscles, exercises: chosen)
    }

    public static func score(_ ex: Exercise, muscle: Muscle, weakSet: Set<Muscle>, loggedCounts: [String: Int]) -> Int {
        var s = 0
        if ex.primaryMuscles.first == muscle { s += 50 }
        s += min(loggedCounts[ex.id] ?? 0, 40) * 2
        if ex.isFavorite { s += 15 }
        if isCurated(ex) { s += 30 }
        s += equipmentScore(ex.equipment)
        let bonusMuscles = (ex.primaryMuscles + ex.secondaryMuscles).filter { $0 != muscle && weakSet.contains($0) }.count
        s += min(bonusMuscles, 2) * 10
        if ex.trackType == .duration { s -= 15 }
        if ex.name.lowercased().contains("stretch") { s -= 60 }
        return s
    }

    private static func isCurated(_ ex: Exercise) -> Bool {
        !ex.id.hasPrefix("x_") && !ex.id.hasPrefix("csv_") && !ex.id.hasPrefix("custom_")
    }

    private static func equipmentScore(_ eq: Equipment) -> Int {
        switch eq {
        case .barbell, .dumbbell, .cable, .machine, .smith, .ezBar, .plateLoaded, .bodyweight:
            return 20
        case .trapBar, .kettlebell, .band:
            return 5
        case .other:
            return -25
        }
    }
}
