import Foundation

public extension Workout {
    var unfinishedSetsCount: Int {
        exercises.reduce(0) { $0 + $1.sets.filter { !$0.completed }.count }
    }

    /// The workout as it goes into the history, or nil when nothing is left of it.
    ///
    /// Sets that are not ticked off are removed. With `completeAll` they are ticked off instead, and empty fields take
    /// last time's numbers; a set without any number is removed then as well.
    func finished(
        at nowMs: Int64,
        completeAll: Bool,
        previous: (_ exerciseId: String) -> [WorkoutSet],
        track: (_ exerciseId: String) -> TrackType?
    ) -> Workout? {
        var copy = tidied
        copy.exercises = copy.exercises.compactMap { entry in
            var kept = entry
            if completeAll {
                let track = track(entry.exerciseId)
                let previous = previous(entry.exerciseId)
                for i in kept.sets.indices where !kept.sets[i].completed {
                    let placeholder = SetFill.placeholder(index: i, sets: kept.sets, previous: previous)
                    let filled = SetFill.fill(set: kept.sets[i], placeholder: placeholder, track: track)
                    guard !SetFill.isBlank(filled) else { continue }
                    kept.sets[i] = filled
                    kept.sets[i].completed = true
                    kept.sets[i].completedAt = nowMs
                }
            }
            kept.sets.removeAll { !$0.completed }
            return kept.sets.isEmpty ? nil : kept
        }
        guard !copy.exercises.isEmpty else { return nil }
        // A superset of which only one exercise is left is not a superset any more.
        let supersets = RoutineSupersets.normalize(copy.exercises.map(\.supersetId))
        for i in copy.exercises.indices { copy.exercises[i].supersetId = supersets[i] }
        copy.finishedAt = max(nowMs, startedAt)
        return copy.tidied
    }
}
