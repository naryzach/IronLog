import Foundation
import SwiftUI
import Combine
#if canImport(IronLogKit)
import IronLogKit
#endif

public final class AppState: ObservableObject {
    @Published public var repository: IronLogRepository
    @Published public var activeWorkout: Workout? = nil
    @Published public var showingPlateCalculator: Bool = false
    @Published public var plateCalculatorTarget: Double = 135.0
    @Published public var restTimerSecondsRemaining: Int? = nil
    private var restTimer: Timer? = nil

    public init(repository: IronLogRepository = IronLogRepository(baseDirectory: IronLogRepository.defaultLocation())) {
        self.repository = repository
    }

    public var exercises: [Exercise] { repository.exercises }
    public var workouts: [Workout] { repository.workouts }
    public var routines: [Routine] { repository.routines }
    public var weightUnit: WeightUnit { repository.weightUnit }

    public func refresh() {
        objectWillChange.send()
    }

    // MARK: - Active Workout

    public func startWorkout(from routine: Routine? = nil) {
        if let routine = routine {
            var workoutExercises: [WorkoutExercise] = []
            for (idx, re) in routine.exercises.enumerated() {
                var sets: [WorkoutSet] = []
                for (sIdx, rs) in re.targetSets.enumerated() {
                    sets.append(WorkoutSet(
                        position: sIdx,
                        weightKg: rs.targetWeightKg ?? 60.0,
                        reps: rs.targetReps ?? 10,
                        type: rs.type
                    ))
                }
                workoutExercises.append(WorkoutExercise(
                    exerciseId: re.exerciseId,
                    position: idx,
                    restSeconds: re.restSeconds,
                    sets: sets
                ))
            }
            activeWorkout = Workout(
                name: routine.name,
                routineId: routine.id,
                exercises: workoutExercises
            )
        } else {
            activeWorkout = Workout(name: "Workout")
        }
        refresh()
    }

    public func finishActiveWorkout() {
        guard var w = activeWorkout else { return }
        w.finishedAt = Int64(Date().timeIntervalSince1970 * 1000)
        repository.saveWorkout(w)
        activeWorkout = nil
        stopRestTimer()
        refresh()
    }

    public func cancelActiveWorkout() {
        activeWorkout = nil
        stopRestTimer()
        refresh()
    }

    public func addExerciseToActiveWorkout(_ exerciseId: String) {
        guard var w = activeWorkout else { return }
        let newEx = WorkoutExercise(
            exerciseId: exerciseId,
            position: w.exercises.count,
            sets: [
                WorkoutSet(position: 0, weightKg: 60.0, reps: 10, type: .normal)
            ]
        )
        w.exercises.append(newEx)
        activeWorkout = w
        refresh()
    }

    public func addSetToExercise(exerciseIndex: Int) {
        guard var w = activeWorkout, exerciseIndex < w.exercises.count else { return }
        var ex = w.exercises[exerciseIndex]
        let lastWeight = ex.sets.last?.weightKg ?? 60.0
        let lastReps = ex.sets.last?.reps ?? 10
        ex.sets.append(WorkoutSet(
            position: ex.sets.count,
            weightKg: lastWeight,
            reps: lastReps,
            type: .normal
        ))
        w.exercises[exerciseIndex] = ex
        activeWorkout = w
        refresh()
    }

    public func removeSetFromExercise(exerciseIndex: Int, setIndex: Int) {
        guard var w = activeWorkout, exerciseIndex < w.exercises.count else { return }
        var ex = w.exercises[exerciseIndex]
        if setIndex < ex.sets.count {
            ex.sets.remove(at: setIndex)
            for (idx, _) in ex.sets.enumerated() {
                ex.sets[idx].position = idx
            }
            w.exercises[exerciseIndex] = ex
            activeWorkout = w
            refresh()
        }
    }

    public func toggleSetCompleted(exerciseIndex: Int, setIndex: Int) {
        guard var w = activeWorkout, exerciseIndex < w.exercises.count else { return }
        var ex = w.exercises[exerciseIndex]
        if setIndex < ex.sets.count {
            ex.sets[setIndex].completed.toggle()
            if ex.sets[setIndex].completed {
                ex.sets[setIndex].completedAt = Int64(Date().timeIntervalSince1970 * 1000)
                startRestTimer(seconds: ex.restSeconds ?? 90)
            }
            w.exercises[exerciseIndex] = ex
            activeWorkout = w
            refresh()
        }
    }

    // MARK: - Rest Timer

    public func startRestTimer(seconds: Int) {
        restTimer?.invalidate()
        restTimerSecondsRemaining = seconds
        restTimer = Timer.scheduledTimer(withTimeInterval: 1.0, repeats: true) { [weak self] t in
            guard let self = self else { return }
            if let cur = self.restTimerSecondsRemaining, cur > 1 {
                self.restTimerSecondsRemaining = cur - 1
            } else {
                self.stopRestTimer()
            }
        }
    }

    public func stopRestTimer() {
        restTimer?.invalidate()
        restTimer = nil
        restTimerSecondsRemaining = nil
    }

    public func displayWeight(fromKg kg: Double) -> String {
        return WeightFormatter.formatKg(kg, unit: weightUnit)
    }
}
