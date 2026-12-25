import Foundation
import SwiftUI
import Combine
#if canImport(UIKit)
import UIKit
#endif
#if canImport(IronLogKit)
import IronLogKit
#endif

public enum AppTab: Int, CaseIterable, Identifiable {
    case today = 0
    case history = 1
    case stats = 2
    case more = 3

    public var id: Int { rawValue }
}

public final class AppState: ObservableObject {
    public let repository: IronLogRepository

    @Published public var selectedTab: AppTab = .today
    @Published public var activeWorkout: Workout? = nil
    /// Non-blocking presentation: when true, the active workout view is open; when false, the user can browse tabs and tap Resume!
    @Published public var presentingActiveWorkout: Bool = false
    @Published public var showingStartSheet: Bool = false
    @Published public var editingRoutineId: String? = nil
    @Published public var showingRoutineEditor: Bool = false

    /// Monotonic rest timer surviving backgrounding via `endDate`.
    @Published public var restTimer: RestTimerState? = nil
    @Published public var nowDate: Date = Date()

    /// Timed-set stopwatch state.
    @Published public var stopwatch: StopwatchState? = nil
    private var stopwatchTargetNotified: Bool = false

    private var ticker: AnyCancellable?

    public init(repository: IronLogRepository = IronLogRepository(baseDirectory: IronLogRepository.defaultLocation())) {
        self.repository = repository
        // Restore any unfinished workout persisted in storage
        if let unfinished = repository.workouts.first(where: { $0.finishedAt == nil }) {
            self.activeWorkout = unfinished
        }
        startTicker()
    }

    deinit {
        ticker?.cancel()
    }

    private func startTicker() {
        ticker = Timer.publish(every: 0.5, on: .main, in: .common)
            .autoconnect()
            .sink { [weak self] date in
                guard let self = self else { return }
                self.nowDate = date
                if let rest = self.restTimer, rest.isExpired(at: date) {
                    self.restTimer = nil
                    self.triggerHapticNotification(0)
                }
                if let sw = self.stopwatch, sw.frozenSec == nil, sw.targetSec > 0, !self.stopwatchTargetNotified {
                    let elapsed = StopwatchMath.elapsedSeconds(startedAtMs: sw.startedAtMs, nowMs: Self.monotonicMs())
                    if elapsed >= sw.targetSec {
                        self.stopwatchTargetNotified = true
                        self.triggerHapticNotification(0)
                    }
                }
            }
    }

    public static func monotonicMs() -> Int64 {
        Int64(ProcessInfo.processInfo.systemUptime * 1000.0)
    }

    public func triggerHapticNotification(_ type: Int = 0) {
        #if canImport(UIKit)
        let gen = UINotificationFeedbackGenerator()
        gen.notificationOccurred(type == 0 ? .success : .warning)
        #endif
    }

    public func triggerHapticImpact() {
        #if canImport(UIKit)
        UIImpactFeedbackGenerator(style: .light).impactOccurred()
        #endif
    }

    public func syncIdleTimer() {
        #if canImport(UIKit)
        let keepOn = presentingActiveWorkout && activeWorkout != nil && settings.keepScreenOn
        UIApplication.shared.isIdleTimerDisabled = keepOn
        #endif
    }

    public func refresh() {
        objectWillChange.send()
    }

    // MARK: - Convenience Accessors

    public var settings: AppSettings { repository.settings }
    public var exercises: [Exercise] { repository.exercises }
    public var exercisesById: [String: Exercise] {
        Dictionary(uniqueKeysWithValues: repository.exercises.map { ($0.id, $0) })
    }
    public var workouts: [Workout] { repository.workouts }
    public var finishedWorkouts: [Workout] {
        repository.workouts
            .filter { $0.finishedAt != nil }
            .sorted { $0.startedAt > $1.startedAt }
    }
    public var routines: [Routine] { repository.routines }
    public var programs: [ProgramEntity] { repository.programs }
    public var weightUnit: WeightUnit { repository.settings.unit }

    public var allSetRecords: [SetRecord] {
        SetRecord.fromFinishedWorkouts(repository.workouts)
    }

    public func exerciseUsageCounts() -> [String: Int] {
        var counts: [String: Int] = [:]
        for w in finishedWorkouts {
            for we in w.exercises {
                let done = we.sets.filter(\.completed).count
                if done > 0 { counts[we.exerciseId, default: 0] += done }
            }
        }
        return counts
    }

    public func updateSettings(_ mutate: (inout AppSettings) -> Void) {
        repository.updateSettings(mutate)
        syncIdleTimer()
        refresh()
    }

    // MARK: - Previous Sets Lookup

    public func previousSets(for exerciseId: String, in workout: Workout) -> [WorkoutSet] {
        let past = finishedWorkouts.filter { $0.id != workout.id && $0.startedAt <= workout.startedAt }
        if settings.previousFromSameWorkout {
            let sameWorkout = past.filter {
                (workout.routineId != nil && $0.routineId == workout.routineId) ||
                $0.name.caseInsensitiveCompare(workout.name) == .orderedSame
            }
            if let found = firstCompletedSets(for: exerciseId, in: sameWorkout) {
                return found
            }
        }
        return firstCompletedSets(for: exerciseId, in: past) ?? []
    }

    private func firstCompletedSets(for exerciseId: String, in workouts: [Workout]) -> [WorkoutSet]? {
        for w in workouts {
            if let entry = w.orderedExercises.first(where: { $0.exerciseId == exerciseId }) {
                let done = entry.orderedSets.filter(\.completed)
                if !done.isEmpty { return done }
            }
        }
        return nil
    }

    public func estimatedOneRmKg(for exerciseId: String) -> Double {
        let stats = Analytics.exerciseStats(records: allSetRecords, exerciseId: exerciseId, formula: settings.oneRmFormula)
        return stats.bestE1rmKg ?? settings.programOneRmKg[exerciseId] ?? 0.0
    }

    // MARK: - Active Workout Lifecycle

    public func startEmptyWorkout() {
        let w = Workout(name: "Workout")
        activeWorkout = w
        repository.saveWorkout(w)
        presentingActiveWorkout = true
        syncIdleTimer()
        refresh()
    }

    public func startWorkout(from routine: Routine) {
        let exMap = exercisesById
        var ssMap: [String: String] = [:]
        var workoutExercises: [WorkoutExercise] = []

        for (idx, re) in routine.orderedExercises.enumerated() {
            let ex = exMap[re.exerciseId]
            let prev = firstCompletedSets(for: re.exerciseId, in: finishedWorkouts) ?? []
            let plan = SetPlan.decode(re.setPlan)
            let oneRm = estimatedOneRmKg(for: re.exerciseId)
            let savedTm = settings.trainingMaxKg[re.exerciseId] ?? 0.0
            let autoTm = savedTm > 0 ? savedTm : SetStructure.deriveTrainingMaxKg(oneRmKg: oneRm, equipment: ex?.equipment, settings: settings)
            let autoWork = SetStructure.deriveWorkingWeightKg(oneRmKg: oneRm, plan: plan, equipment: ex?.equipment, settings: settings)

            let seeds = SetStructure.forRoutine(
                plan: plan,
                targetSets: re.targetSetsCount,
                previous: prev,
                autoOneRmKg: oneRm,
                autoTrainingMaxKg: autoTm,
                autoWorkingWeightKg: autoWork,
                equipment: ex?.equipment,
                settings: settings
            )

            let sets = seeds.enumerated().map { sIdx, seed in
                WorkoutSet(
                    position: sIdx,
                    weightKg: seed.weightKg,
                    reps: seed.reps,
                    type: seed.type,
                    completed: false,
                    isTrainingWeight: seed.isTrainingWeight,
                    trainingWeightPercent: seed.trainingWeightPercent,
                    trainingMaxPercent: seed.trainingMaxPercent
                )
            }

            let usesTm = seeds.contains { $0.trainingMaxPercent != nil }
            let mappedSS: String? = re.supersetId.map { old in
                if let m = ssMap[old] { return m }
                let fresh = RoutineSupersets.newId()
                ssMap[old] = fresh
                return fresh
            }

            workoutExercises.append(WorkoutExercise(
                exerciseId: re.exerciseId,
                position: idx,
                notes: re.notes,
                restSeconds: re.restSeconds,
                supersetId: mappedSS,
                trainingMaxKg: usesTm ? autoTm : nil,
                defaultTrainingMaxKg: usesTm ? autoTm : nil,
                sets: sets
            ))
        }

        let w = Workout(name: routine.name, notes: routine.notes, routineId: routine.id, exercises: workoutExercises)
        activeWorkout = w
        repository.saveWorkout(w)
        presentingActiveWorkout = true
        syncIdleTimer()
        refresh()
    }

    public func repeatWorkout(_ source: Workout) {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        var ssMap: [String: String] = [:]
        let exercisesCopy = source.orderedExercises.enumerated().map { idx, we -> WorkoutExercise in
            let mappedSS: String? = we.supersetId.map { old in
                if let m = ssMap[old] { return m }
                let fresh = RoutineSupersets.newId()
                ssMap[old] = fresh
                return fresh
            }
            let sets = we.orderedSets.enumerated().map { sIdx, s in
                WorkoutSet(position: sIdx, weightKg: 0, reps: 0, durationSec: 0, type: s.type, completed: false)
            }
            return WorkoutExercise(
                exerciseId: we.exerciseId,
                position: idx,
                notes: we.notes,
                restSeconds: we.restSeconds,
                supersetId: mappedSS,
                trainingMaxKg: we.trainingMaxKg,
                defaultTrainingMaxKg: we.defaultTrainingMaxKg,
                sets: sets.isEmpty ? [WorkoutSet(position: 0)] : sets
            )
        }
        let w = Workout(name: source.name, startedAt: now, notes: "", routineId: source.routineId, exercises: exercisesCopy)
        activeWorkout = w
        repository.saveWorkout(w)
        presentingActiveWorkout = true
        syncIdleTimer()
        refresh()
    }

    public func createPastWorkout() -> Workout {
        let cal = Calendar.current
        let yesterday = cal.date(byAdding: .day, value: -1, to: Date()) ?? Date()
        var comps = cal.dateComponents([.year, .month, .day], from: yesterday)
        comps.hour = 18
        comps.minute = 0
        let start = cal.date(from: comps) ?? yesterday
        let startMs = Int64(start.timeIntervalSince1970 * 1000)
        let w = Workout(name: "Past Workout", startedAt: startMs, finishedAt: startMs + 3600 * 1000)
        repository.saveWorkout(w)
        refresh()
        return w
    }

    public func mutateActiveWorkout(_ mutate: (inout Workout) -> Void) {
        guard var w = activeWorkout else { return }
        mutate(&w)
        // Normalize positions and orphaned supersets
        let ordered = w.exercises
        let normSS = RoutineSupersets.normalize(ordered.map(\.supersetId))
        var fixed = ordered
        for i in fixed.indices {
            fixed[i].position = i
            fixed[i].supersetId = normSS[i]
            for j in fixed[i].sets.indices {
                fixed[i].sets[j].position = j
            }
        }
        w.exercises = fixed
        activeWorkout = w
        repository.saveWorkout(w)
        refresh()
    }

    public func finishActiveWorkout(discardUnfinishedSets: Bool = true) -> Workout? {
        guard var w = activeWorkout else { return nil }
        _ = stopStopwatch()
        if discardUnfinishedSets {
            w.exercises = w.exercises.compactMap { ex in
                var copy = ex
                copy.sets = copy.sets.filter(\.completed)
                return copy.sets.isEmpty ? nil : copy
            }
        }
        w.finishedAt = Int64(Date().timeIntervalSince1970 * 1000)
        repository.saveWorkout(w)
        activeWorkout = nil
        presentingActiveWorkout = false
        stopRestTimer()
        syncIdleTimer()
        refresh()
        return w
    }

    public func discardActiveWorkout() {
        if let id = activeWorkout?.id {
            repository.deleteWorkout(id: id)
        }
        _ = stopStopwatch()
        activeWorkout = nil
        presentingActiveWorkout = false
        stopRestTimer()
        syncIdleTimer()
        refresh()
    }

    public func minimizeActiveWorkout() {
        presentingActiveWorkout = false
        syncIdleTimer()
        refresh()
    }

    public func resumeActiveWorkout() {
        guard activeWorkout != nil else { return }
        presentingActiveWorkout = true
        syncIdleTimer()
        refresh()
    }

    // MARK: - Workout Exercise & Set Operations

    public func addExercisesToActiveWorkout(_ ids: [String], asSuperset: Bool = false) {
        guard !ids.isEmpty else { return }
        let ssId = (asSuperset && ids.count > 1) ? RoutineSupersets.newId() : nil
        mutateActiveWorkout { w in
            for id in ids {
                let prev = firstCompletedSets(for: id, in: finishedWorkouts) ?? []
                let seeds = SetStructure.fromPrevious(prev)
                let sets = seeds.enumerated().map { idx, seed in
                    WorkoutSet(position: idx, weightKg: seed.weightKg, reps: seed.reps, type: seed.type)
                }
                w.exercises.append(WorkoutExercise(
                    exerciseId: id,
                    position: w.exercises.count,
                    restSeconds: nil,
                    supersetId: ssId,
                    sets: sets
                ))
            }
        }
    }

    public func addSet(entryId: String, type: SetType = .normal) {
        mutateActiveWorkout { w in
            guard let idx = w.exercises.firstIndex(where: { $0.id == entryId }) else { return }
            let newSet = WorkoutSet(position: w.exercises[idx].sets.count, weightKg: 0, reps: 0, type: type)
            if type == .warmup {
                // Insert warm-up after existing warm-ups at the top
                let insertIdx = w.exercises[idx].sets.firstIndex(where: { $0.type != .warmup }) ?? w.exercises[idx].sets.count
                w.exercises[idx].sets.insert(newSet, at: insertIdx)
            } else {
                w.exercises[idx].sets.append(newSet)
            }
        }
    }

    public func updateSet(entryId: String, updated: WorkoutSet) {
        let exMap = exercisesById
        mutateActiveWorkout { w in
            guard let eIdx = w.exercises.firstIndex(where: { $0.id == entryId }),
                  let sIdx = w.exercises[eIdx].sets.firstIndex(where: { $0.id == updated.id }) else { return }
            w.exercises[eIdx].sets[sIdx] = updated
            if updated.isTrainingWeight {
                let eq = exMap[w.exercises[eIdx].exerciseId]?.equipment
                w.exercises[eIdx].sets = SetStructure.syncFromTrainingWeight(
                    sets: w.exercises[eIdx].sets,
                    trainingWeightKg: updated.weightKg,
                    equipment: eq,
                    settings: settings
                )
            }
        }
    }

    public func updateTrainingMax(entryId: String, newTmKg: Double) {
        let exMap = exercisesById
        mutateActiveWorkout { w in
            guard let eIdx = w.exercises.firstIndex(where: { $0.id == entryId }) else { return }
            w.exercises[eIdx].trainingMaxKg = newTmKg
            let eq = exMap[w.exercises[eIdx].exerciseId]?.equipment
            w.exercises[eIdx].sets = SetStructure.syncFromTrainingMax(
                sets: w.exercises[eIdx].sets,
                trainingMaxKg: newTmKg,
                equipment: eq,
                settings: settings
            )
        }
    }

    public func toggleSetCompleted(entryId: String, setId: String) {
        guard let w = activeWorkout,
              let eIdx = w.exercises.firstIndex(where: { $0.id == entryId }),
              let sIdx = w.exercises[eIdx].sets.firstIndex(where: { $0.id == setId }) else { return }

        let entry = w.exercises[eIdx]
        var set = entry.sets[sIdx]
        let ex = exercisesById[entry.exerciseId]
        let track = ex?.trackType ?? .weightReps

        // If stopwatch is running on this set, stop and adopt its elapsed seconds
        if let sw = stopwatch, sw.setId == set.id {
            let secs = stopStopwatch()
            if secs > 0 { set.durationSec = secs }
        }

        let becomingDone = !set.completed
        if becomingDone {
            // Auto-adopt ghost placeholder for blank fields!
            let prev = previousSets(for: entry.exerciseId, in: w)
            let ph = SetFill.placeholder(index: sIdx, sets: entry.sets, previous: prev)
            set = SetFill.fill(set: set, placeholder: ph, track: track)
            set.completed = true
            set.completedAt = Int64(Date().timeIntervalSince1970 * 1000)
        } else {
            set.completed = false
            set.completedAt = nil
        }

        var shouldStartRest = false
        var restSecs = entry.restSeconds ?? settings.defaultRestSeconds

        mutateActiveWorkout { workout in
            guard let ei = workout.exercises.firstIndex(where: { $0.id == entryId }),
                  let si = workout.exercises[ei].sets.firstIndex(where: { $0.id == setId }) else { return }
            workout.exercises[ei].sets[si] = set
            if becomingDone && settings.autoStartRest {
                if let run = Supersets.runOf(workout.exercises, entryId: entryId) {
                    shouldStartRest = Supersets.roundComplete(run, entryId: entryId)
                    if shouldStartRest {
                        restSecs = run.compactMap(\.restSeconds).max() ?? settings.defaultRestSeconds
                    }
                } else {
                    shouldStartRest = true
                }
            }
        }

        if becomingDone {
            triggerHapticImpact()
            if shouldStartRest && restSecs > 0 {
                startRestTimer(seconds: restSecs)
            }
        }
    }

    public func deleteSet(entryId: String, setId: String) -> (entryId: String, set: WorkoutSet, index: Int)? {
        guard let w = activeWorkout,
              let eIdx = w.exercises.firstIndex(where: { $0.id == entryId }),
              let sIdx = w.exercises[eIdx].sets.firstIndex(where: { $0.id == setId }) else { return nil }
        let removed = w.exercises[eIdx].sets[sIdx]
        if stopwatch?.setId == setId { _ = stopStopwatch() }
        mutateActiveWorkout { workout in
            if let ei = workout.exercises.firstIndex(where: { $0.id == entryId }),
               let si = workout.exercises[ei].sets.firstIndex(where: { $0.id == setId }) {
                workout.exercises[ei].sets.remove(at: si)
            }
        }
        return (entryId, removed, sIdx)
    }

    public func restoreDeletedSet(entryId: String, set: WorkoutSet, index: Int) {
        mutateActiveWorkout { workout in
            guard let ei = workout.exercises.firstIndex(where: { $0.id == entryId }) else { return }
            let clamped = min(max(0, index), workout.exercises[ei].sets.count)
            workout.exercises[ei].sets.insert(set, at: clamped)
        }
    }

    public func joinExerciseWithNext(index: Int) {
        mutateActiveWorkout { w in
            let nextIds = RoutineSupersets.joinWithNext(w.exercises.map(\.supersetId), index: index)
            for i in w.exercises.indices { w.exercises[i].supersetId = nextIds[i] }
        }
    }

    public func leaveSuperset(index: Int) {
        mutateActiveWorkout { w in
            let nextIds = RoutineSupersets.leave(w.exercises.map(\.supersetId), index: index)
            for i in w.exercises.indices { w.exercises[i].supersetId = nextIds[i] }
        }
    }

    public func moveExercise(from index: Int, delta: Int) {
        mutateActiveWorkout { w in
            let to = min(max(0, index + delta), w.exercises.count - 1)
            guard to != index else { return }
            let item = w.exercises.remove(at: index)
            w.exercises.insert(item, at: to)
        }
    }

    public func moveExercises(from source: IndexSet, to destination: Int) {
        mutateActiveWorkout { w in
            w.exercises.move(fromOffsets: source, toOffset: destination)
        }
    }

    public func replaceExercise(entryId: String, with newExerciseId: String) {
        mutateActiveWorkout { w in
            guard let idx = w.exercises.firstIndex(where: { $0.id == entryId }) else { return }
            w.exercises[idx].exerciseId = newExerciseId
        }
    }

    public func removeExercise(entryId: String) {
        mutateActiveWorkout { w in
            w.exercises.removeAll { $0.id == entryId }
        }
    }

    public func saveWorkoutAsRoutine(_ workout: Workout, name: String) -> Routine {
        var ssMap: [String: String] = [:]
        let items: [RoutineExercise] = workout.orderedExercises.enumerated().map { idx, we in
            let mappedSS: String? = we.supersetId.map { old in
                if let m = ssMap[old] { return m }
                let fresh = RoutineSupersets.newId()
                ssMap[old] = fresh
                return fresh
            }
            let done = we.orderedSets.filter(\.completed)
            let working = done.filter { $0.type != .warmup }
            let reps = working.map(\.reps).filter { $0 > 0 }
            let plan = done.isEmpty ? nil : SetPlan.encode(done.map {
                PlannedSet(type: $0.type, weightKg: $0.weightKg > 0 ? $0.weightKg : nil, reps: $0.reps > 0 ? $0.reps : nil)
            })
            return RoutineExercise(
                exerciseId: we.exerciseId,
                position: idx,
                targetSetsCount: max(1, working.count),
                repsMin: reps.min() ?? 8,
                repsMax: reps.max() ?? 12,
                restSeconds: we.restSeconds,
                notes: we.notes,
                setPlan: plan,
                supersetId: mappedSS
            )
        }
        let r = Routine(name: name.isEmpty ? workout.name : name, notes: workout.notes, exercises: items)
        repository.saveRoutine(r)
        refresh()
        return r
    }

    // MARK: - Rest Timer (Monotonic)

    public func startRestTimer(seconds: Int) {
        let secs = max(1, seconds)
        restTimer = RestTimerState(endDate: Date().addingTimeInterval(Double(secs)), totalSeconds: secs)
        refresh()
    }

    public func adjustRestTimer(by deltaSeconds: Int) {
        guard let cur = restTimer else { return }
        restTimer = cur.adjusted(by: deltaSeconds, now: Date())
        refresh()
    }

    public func stopRestTimer() {
        restTimer = nil
        refresh()
    }

    // MARK: - Timed-Set Stopwatch

    public func startStopwatch(workoutId: String, setId: String, targetSec: Int) {
        stopwatchTargetNotified = false
        stopwatch = StopwatchState(
            workoutId: workoutId,
            setId: setId,
            startedAtMs: Self.monotonicMs(),
            targetSec: max(0, targetSec)
        )
        refresh()
    }

    public func stopStopwatch() -> Int {
        guard let cur = stopwatch else { return 0 }
        let secs = cur.frozenSec ?? StopwatchMath.elapsedSeconds(startedAtMs: cur.startedAtMs, nowMs: Self.monotonicMs())
        stopwatch = nil
        stopwatchTargetNotified = false
        refresh()
        return secs
    }

    public func currentStopwatchSeconds(for setId: String) -> Int {
        guard let sw = stopwatch, sw.setId == setId else { return 0 }
        return sw.frozenSec ?? StopwatchMath.elapsedSeconds(startedAtMs: sw.startedAtMs, nowMs: Self.monotonicMs())
    }
}
