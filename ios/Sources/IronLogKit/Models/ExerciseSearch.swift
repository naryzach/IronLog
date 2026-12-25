import Foundation

/// The filters of an exercise list.
public struct ExerciseSearch: Equatable, Sendable {
    /// Every word has to be found in the name, the equipment or the muscles, in any order.
    public var text = ""
    public var group: MuscleGroup?
    public var equipment: Equipment?
    public var favoritesOnly = false
    public var archived = false

    public init() {}

    /// - Parameter usage: completed sets per exercise. When given, the exercises with the most come first.
    public func results(in exercises: [Exercise], usage: [String: Int]? = nil) -> [Exercise] {
        let words = text.lowercased().split(whereSeparator: \.isWhitespace)
        // Names are put together from parts, so work each one out once and not in every comparison.
        let found: [(exercise: Exercise, name: String, uses: Int)] = exercises.compactMap { exercise in
            guard exercise.isArchived == archived else { return nil }
            if favoritesOnly && !exercise.isFavorite { return nil }
            if let group, !exercise.primaryMuscles.contains(where: { $0.group == group }) { return nil }
            if let equipment, exercise.equipment != equipment { return nil }
            let name = exercise.displayName.lowercased()
            if !words.isEmpty {
                let everything = "\(name) \(exercise.name) \(exercise.equipmentLabel) \(exercise.muscleSummary(max: 6))".lowercased()
                guard words.allSatisfy({ everything.contains($0) }) else { return nil }
            }
            return (exercise, name, usage?[exercise.id] ?? 0)
        }
        return found.sorted { a, b in
            if a.uses != b.uses { return a.uses > b.uses }
            if a.exercise.isFavorite != b.exercise.isFavorite { return a.exercise.isFavorite }
            if a.name != b.name { return a.name < b.name }
            return a.exercise.id < b.exercise.id
        }.map(\.exercise)
    }
}
