import Foundation
import SwiftUI
import UserNotifications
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
    private var workoutScreenIsClosing = false
    private var reopenWorkoutScreen = false
    private var closings = 0
    @Published public var showingStartSheet: Bool = false
    @Published public var editingRoutineId: String? = nil
    @Published public var showingRoutineEditor: Bool = false

    /// Counts down to `endDate`, so it stays right while the app is in the background.
    @Published public var restTimer: RestTimerState? = nil
    /// Timed-set stopwatch state.
    @Published public var stopwatch: StopwatchState? = nil
    /// Somebody tried to start a workout while another one is still open.
    @Published public var showingAlreadyRunning: Bool = false
    /// The workout that was just finished, to show what it added up to once its screen has closed.
    public var justFinished: Workout? = nil
    @Published public var dataProblem: DataFile.Problem? = nil

    private var restEnd: Timer?
    private var stopwatchTarget: Timer?
    private var observers: [NSObjectProtocol] = []

    public init(repository: IronLogRepository = IronLogRepository(baseDirectory: IronLogRepository.defaultLocation(), saveDelay: 0.4)) {
        self.repository = repository
        self.activeWorkout = repository.unfinishedWorkout
        repository.file.onProblem { [weak self] problem in self?.dataProblem = problem }
        #if canImport(UIKit)
        let center = NotificationCenter.default
        for name in [UIApplication.willResignActiveNotification, UIApplication.willTerminateNotification] {
            observers.append(center.addObserver(forName: name, object: nil, queue: .main) { [weak self] _ in
                self?.repository.flush()
            })
        }
        observers.append(center.addObserver(forName: UIApplication.didBecomeActiveNotification, object: nil, queue: .main) { [weak self] _ in
            self?.checkTimers()
        })
        #endif
    }

    deinit {
        observers.forEach(NotificationCenter.default.removeObserver)
    }

    /// Timers stand still while the app is in the background, so look again when it is back.
    private func checkTimers() {
        if restTimer?.isExpired() == true { restTimer = nil }
        scheduleRestEnd()
        scheduleStopwatchTarget()
    }

    private func scheduleRestEnd() {
        restEnd?.invalidate()
        restEnd = nil
        guard let rest = restTimer else { return }
        restEnd = after(rest.endDate.timeIntervalSinceNow) { [weak self] in
            guard let self, self.restTimer?.isExpired() == true else { return }
            self.restTimer = nil
            self.triggerHapticNotification(0)
        }
    }

    private func scheduleStopwatchTarget() {
        stopwatchTarget?.invalidate()
        stopwatchTarget = nil
        guard let running = stopwatch, running.frozenSec == nil, running.targetSec > 0 else { return }
        let left = Double(running.targetSec) - Double(StopwatchMath.nowMs() - running.startedAtMs) / 1000
        guard left > 0 else { return }
        stopwatchTarget = after(left) { [weak self] in self?.triggerHapticNotification(0) }
    }

    private func after(_ seconds: TimeInterval, _ action: @escaping () -> Void) -> Timer {
        let timer = Timer(timeInterval: max(0.05, seconds), repeats: false) { _ in action() }
        RunLoop.main.add(timer, forMode: .common)
        return timer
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
    public var exercisesById: [String: Exercise] { derived.exercisesById }
    public var workouts: [Workout] { repository.workouts }
    /// Newest first.
    public var finishedWorkouts: [Workout] { derived.finished }
    public var routines: [Routine] { repository.routines }
    public var programs: [ProgramEntity] { repository.programs }
    public var weightUnit: WeightUnit { repository.settings.unit }
    public var allSetRecords: [SetRecord] { derived.records }

    /// Completed sets per exercise.
    public func exerciseUsageCounts() -> [String: Int] { derived.usage }

    /// Things the screens ask for many times while they are drawn, worked out once for every change of the data.
    private struct Derived {
        let revision: Int
        let exercisesById: [String: Exercise]
        let finished: [Workout]
        let records: [SetRecord]
        let usage: [String: Int]
    }

    private var lastDerived: Derived?

    private var derived: Derived {
        if let lastDerived, lastDerived.revision == repository.revision { return lastDerived }
        let revision = repository.revision
        let records = SetRecord.fromFinishedWorkouts(repository.workouts)
        let fresh = Derived(
            revision: revision,
            exercisesById: Dictionary(repository.exercises.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first }),
            finished: repository.workouts.filter { $0.finishedAt != nil }.sorted { $0.startedAt > $1.startedAt },
            records: records,
            usage: records.reduce(into: [:]) { $0[$1.exerciseId, default: 0] += 1 }
        )
        lastDerived = fresh
        return fresh
    }

    // MARK: - One screen after another

    /// What to do once the open sheet has closed. iOS ignores a screen that is opened while another one is closing.
    private var afterSheet: (() -> Void)?

    public func whenSheetCloses(_ action: @escaping () -> Void) { afterSheet = action }

    /// To be called by the `onDismiss` of a sheet.
    public func sheetClosed() {
        let action = afterSheet
        afterSheet = nil
        action?()
    }

    public func openRoutineEditor(_ id: String?) {
        editingRoutineId = id
        showingRoutineEditor = true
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

    /// iOS drops a screen that is opened while the last one is still sliding away. It would stay "open" but unseen, and
    /// Resume would do nothing. So opening waits until the workout screen is really gone.
    private func showWorkoutScreen() {
        if workoutScreenIsClosing { reopenWorkoutScreen = true } else { presentingActiveWorkout = true }
    }

    private func hideWorkoutScreen() {
        reopenWorkoutScreen = false
        guard presentingActiveWorkout else { return }
        presentingActiveWorkout = false
        workoutScreenIsClosing = true
        closings += 1
        let closing = closings
        // In case iOS never says that it is gone.
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) { [weak self] in
            if self?.closings == closing { self?.workoutScreenClosed() }
        }
    }

    /// The workout screen has left the display.
    public func workoutScreenClosed() {
        guard workoutScreenIsClosing else { return }
        workoutScreenIsClosing = false
        guard reopenWorkoutScreen, activeWorkout != nil else { return }
        reopenWorkoutScreen = false
        justFinished = nil
        presentingActiveWorkout = true
        syncIdleTimer()
    }

    /// Opens a new workout. Only one can be in progress, so one that is open already is never replaced without asking.
    private func begin(_ workout: Workout) {
        guard activeWorkout == nil else {
            showingAlreadyRunning = true
            return
        }
        activeWorkout = workout
        repository.saveWorkout(workout)
        showWorkoutScreen()
        syncIdleTimer()
        refresh()
    }

    /// Takes up the unfinished workout that is in the data, after an import replaced all of it.
    public func reloadActiveWorkout() {
        stopStopwatch()
        stopRestTimer()
        activeWorkout = repository.unfinishedWorkout
        if activeWorkout == nil { hideWorkoutScreen() }
        syncIdleTimer()
        refresh()
    }

    public func startEmptyWorkout() {
        begin(Workout(name: "Workout"))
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

        begin(Workout(name: routine.name, notes: routine.notes, routineId: routine.id, exercises: workoutExercises))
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
        begin(Workout(name: source.name, startedAt: now, notes: "", routineId: source.routineId, exercises: exercisesCopy))
    }

    /// A form for a workout that was done earlier. It is only stored when the user saves it.
    public func draftOfPastWorkout() -> Workout {
        let cal = Calendar.current
        let yesterday = cal.date(byAdding: .day, value: -1, to: Date()) ?? Date()
        var comps = cal.dateComponents([.year, .month, .day], from: yesterday)
        comps.hour = 18
        comps.minute = 0
        let start = cal.date(from: comps) ?? yesterday
        let startMs = Int64(start.timeIntervalSince1970 * 1000)
        return Workout(name: "Past workout", startedAt: startMs, finishedAt: startMs + 3600 * 1000)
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

    /// Finishes the workout. Sets that are not ticked off are removed, or with `completeAll` ticked off.
    /// A workout with nothing in it is not kept.
    public func finishActiveWorkout(completeAll: Bool = false) {
        // A hold that is still being timed keeps its time.
        if let running = stopwatch {
            let seconds = stopStopwatch()
            mutateActiveWorkout { w in
                for i in w.exercises.indices {
                    if let j = w.exercises[i].sets.firstIndex(where: { $0.id == running.setId }), seconds > 0 {
                        w.exercises[i].sets[j].durationSec = seconds
                    }
                }
            }
        }
        guard let open = activeWorkout else { return }
        let exMap = exercisesById
        let finished = open.finished(
            at: Int64(Date().timeIntervalSince1970 * 1000),
            completeAll: completeAll,
            previous: { previousSets(for: $0, in: open) },
            track: { exMap[$0]?.trackType }
        )
        guard let finished else {
            discardActiveWorkout()
            return
        }
        repository.saveWorkout(finished)
        repository.flush()
        activeWorkout = nil
        justFinished = finished
        hideWorkoutScreen()
        stopRestTimer()
        syncIdleTimer()
        refresh()
    }

    public func discardActiveWorkout() {
        if let id = activeWorkout?.id {
            repository.deleteWorkout(id: id)
        }
        _ = stopStopwatch()
        activeWorkout = nil
        hideWorkoutScreen()
        stopRestTimer()
        syncIdleTimer()
        refresh()
    }

    public func minimizeActiveWorkout() {
        hideWorkoutScreen()
        syncIdleTimer()
        refresh()
    }

    public func resumeActiveWorkout() {
        guard activeWorkout != nil else { return }
        showWorkoutScreen()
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
            w.exercises[eIdx].sets[sIdx] = updated.limited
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
            let newTmKg = Limits.weightKg(newTmKg)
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
        restTimerChanged()
    }

    private func restTimerChanged() {
        scheduleRestEnd()
        RestAlert.update(restTimer?.endDate)
    }

    public func adjustRestTimer(by deltaSeconds: Int) {
        guard let cur = restTimer else { return }
        restTimer = cur.adjusted(by: deltaSeconds, now: Date())
        restTimerChanged()
    }

    public func stopRestTimer() {
        guard restTimer != nil else { return }
        restTimer = nil
        restTimerChanged()
    }

    // MARK: - Timed-Set Stopwatch

    public func startStopwatch(workoutId: String, setId: String, targetSec: Int) {
        stopwatch = StopwatchState(
            workoutId: workoutId,
            setId: setId,
            startedAtMs: StopwatchMath.nowMs(),
            targetSec: max(0, targetSec)
        )
        scheduleStopwatchTarget()
    }

    @discardableResult
    public func stopStopwatch() -> Int {
        guard let cur = stopwatch else { return 0 }
        let secs = cur.frozenSec ?? StopwatchMath.elapsedSeconds(startedAtMs: cur.startedAtMs, nowMs: StopwatchMath.nowMs())
        stopwatch = nil
        scheduleStopwatchTarget()
        return secs
    }

    public func currentStopwatchSeconds(for setId: String) -> Int {
        guard let sw = stopwatch, sw.setId == setId else { return 0 }
        return sw.frozenSec ?? StopwatchMath.elapsedSeconds(startedAtMs: sw.startedAtMs, nowMs: StopwatchMath.nowMs())
    }
}

// MARK: - Notification at the end of the rest

/// Tells the user that the rest is over when the phone is locked or another app is open. While IronLog itself is on the
/// screen, iOS does not show it, and the app gives a buzz instead.
enum RestAlert {
    private static let id = "rest-over"
    private static var wanted: Date?

    static func update(_ end: Date?) {
        let center = UNUserNotificationCenter.current()
        center.removePendingNotificationRequests(withIdentifiers: [id])
        center.removeDeliveredNotifications(withIdentifiers: [id])
        wanted = end
        guard let end, end.timeIntervalSinceNow > 1 else { return }
        center.requestAuthorization(options: [.alert, .sound]) { granted, _ in
            DispatchQueue.main.async { if granted { add(end) } }
        }
    }

    private static func add(_ end: Date) {
        // The question may have been answered late, or the rest skipped meanwhile.
        guard wanted == end, end.timeIntervalSinceNow > 1 else { return }
        let content = UNMutableNotificationContent()
        content.title = "Rest is over"
        content.body = "Time for your next set."
        content.sound = .default
        let trigger = UNTimeIntervalNotificationTrigger(timeInterval: end.timeIntervalSinceNow, repeats: false)
        UNUserNotificationCenter.current().add(UNNotificationRequest(identifier: id, content: content, trigger: trigger))
    }
}
