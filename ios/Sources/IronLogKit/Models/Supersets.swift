import Foundation

public struct SupersetMark: Equatable, Hashable, Sendable {
    public let position: Int
    public let size: Int
    public let slot: Int

    public init(position: Int, size: Int, slot: Int) {
        self.position = position
        self.size = size
        self.slot = slot
    }
}

/// Supersets on a list of optional superset IDs (used by routines, workouts, history, summaries).
public enum RoutineSupersets {
    /// Contiguous index ranges of 2+ neighbors sharing a non-nil `supersetId`.
    public static func runs(_ ids: [String?]) -> [Range<Int>] {
        var out: [Range<Int>] = []
        var i = 0
        while i < ids.count {
            let id = ids[i]
            var j = i + 1
            if let id = id {
                while j < ids.count && ids[j] == id { j += 1 }
                if j - i >= 2 {
                    out.append(i..<j)
                }
            }
            i = j
        }
        return out
    }

    /// `(position, size)` (1-based) for the exercise at `index`, or `nil`.
    public static func partOf(_ ids: [String?], index: Int) -> (position: Int, size: Int)? {
        guard let run = runs(ids).first(where: { $0.contains(index) }) else { return nil }
        return (index - run.lowerBound + 1, run.count)
    }

    /// Clears any orphaned or separated superset IDs that are not part of a 2+ contiguous run.
    public static func normalize(_ ids: [String?]) -> [String?] {
        var keep = Set<Int>()
        for run in runs(ids) {
            for idx in run { keep.insert(idx) }
        }
        return ids.enumerated().map { idx, id in keep.contains(idx) ? id : nil }
    }

    /// Joins `index` with `index + 1`, merging existing supersets if either already belongs to one.
    public static func joinWithNext(
        _ ids: [String?],
        index: Int,
        newId: () -> String = { UUID().uuidString }
    ) -> [String?] {
        guard index >= 0 && index < ids.count - 1 else { return ids }
        let upper = ids[index]
        let lower = ids[index + 1]
        let group = upper ?? lower ?? newId()
        return ids.enumerated().map { i, id in
            if i == index || i == index + 1 {
                return group
            }
            if let id = id, (id == upper || id == lower) {
                return group
            }
            return id
        }
    }

    /// Removes the exercise at `index` from its superset.
    public static func leave(_ ids: [String?], index: Int) -> [String?] {
        guard ids.indices.contains(index) else { return ids }
        var copy = ids
        copy[index] = nil
        return normalize(copy)
    }

    public static func newId() -> String {
        UUID().uuidString
    }
}

/// Color & position marks for supersets (cycles across 6 fixed hue-separated slots).
public enum SupersetMarks {
    public static let slots = 6

    public static func of(_ ids: [String?]) -> [SupersetMark?] {
        var out: [SupersetMark?] = Array(repeating: nil, count: ids.count)
        for (n, run) in RoutineSupersets.runs(ids).enumerated() {
            for i in run {
                out[i] = SupersetMark(
                    position: i - run.lowerBound + 1,
                    size: run.count,
                    slot: n % slots
                )
            }
        }
        return out
    }

    public static func ofExercises(_ entries: [WorkoutExercise]) -> [SupersetMark?] {
        of(entries.map(\.supersetId))
    }

    public static func ofRoutineExercises(_ entries: [RoutineExercise]) -> [SupersetMark?] {
        of(entries.map(\.supersetId))
    }
}

/// Active workout superset logic (alternation and round-complete rest trigger).
public enum Supersets {
    public static func runs(_ entries: [WorkoutExercise]) -> [[WorkoutExercise]] {
        RoutineSupersets.runs(entries.map(\.supersetId)).map { Array(entries[$0]) }
    }

    public static func runOf(_ entries: [WorkoutExercise], entryId: String) -> [WorkoutExercise]? {
        runs(entries).first { run in run.contains { $0.id == entryId } }
    }

    public static func orphans(_ entries: [WorkoutExercise]) -> [WorkoutExercise] {
        let inRun = Set(runs(entries).flatMap { $0.map(\.id) })
        return entries.filter { $0.supersetId != nil && !inRun.contains($0.id) }
    }

    private static func doneCount(_ e: WorkoutExercise) -> Int {
        e.sets.filter(\.completed).count
    }

    /// Which exercise of the superset to log next: fewest completed sets, earliest first. `nil` when all finished.
    public static func next(_ run: [WorkoutExercise]) -> WorkoutExercise? {
        let candidates = run.enumerated().filter { _, e in e.sets.contains { !$0.completed } }
        return candidates.min { a, b in
            let da = doneCount(a.element)
            let db = doneCount(b.element)
            if da != db { return da < db }
            return a.offset < b.offset
        }?.element
    }

    /// True when `entryId` just finished a set that completes a round of its superset (every other exercise has
    /// done at least `min(n, other.sets.count)` sets) — which is when the rest timer should start.
    public static func roundComplete(_ run: [WorkoutExercise], entryId: String) -> Bool {
        guard let mine = run.first(where: { $0.id == entryId }) else { return true }
        let n = doneCount(mine)
        return !run.filter { $0.id != entryId }.contains { other in
            doneCount(other) < min(n, other.sets.count)
        }
    }
}
