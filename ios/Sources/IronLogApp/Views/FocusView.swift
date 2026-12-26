import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

/// Android-parity Focus Mode: one set at a time, big 60pt +/- steppers, step-size cycling pill,
/// tap-to-type exact value, timed-set stopwatch, 34pt 1RM Calc & Pin Stats buttons, full-screen
/// circular rest countdown with Up Next, superset auto-alternation, and finished Focus state.
public struct FocusView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette

    let workout: Workout
    let onOpenExercise: (String) -> Void
    let onReplaceExercise: (String) -> Void
    let onAddExercise: () -> Void
    let onOpenPlates: (WorkoutExercise, WorkoutSet) -> Void
    let onEditTrainingMax: (WorkoutExercise) -> Void
    let onOpenOneRmSheet: (Double, Int) -> Void
    let onFinish: () -> Void

    @State private var pinnedEntryId: String? = nil
    @State private var weightStepIdx: Int = 0
    @State private var secondStepIdx: Int = 0
    @State private var exactInputTarget: ExactInputMode? = nil
    @State private var exactInputText: String = ""

    private enum ExactInputMode: String, Identifiable {
        case weight, reps, seconds
        var id: String { rawValue }
    }

    public var body: some View {
        let entries = workout.orderedExercises
        let marks = SupersetMarks.ofExercises(entries)
        let exMap = appState.exercisesById
        let pinnedEntry = entries.first { $0.id == pinnedEntryId && $0.sets.contains { !$0.completed } }
        let firstOpen = entries.first { $0.sets.contains { !$0.completed } }
        let current: WorkoutExercise? = pinnedEntry ?? firstOpen.flatMap { e in
            if let run = Supersets.runOf(entries, entryId: e.id) {
                return Supersets.next(run) ?? e
            }
            return e
        }
        let currentMark: SupersetMark? = current.flatMap { cur in
            guard let idx = entries.firstIndex(where: { $0.id == cur.id }) else { return nil }
            return marks[idx]
        }

        if let rest = appState.restTimer {
            restOverlay(rest: rest, nextEntry: current, exMap: exMap)
        } else if let cur = current {
            activeSetView(entry: cur, entries: entries, marks: marks, currentMark: currentMark, exMap: exMap)
        } else {
            finishedStateView(entries: entries)
        }
    }

    // MARK: - Full-Screen Circular Rest Countdown

    private func restOverlay(rest: RestTimerState, nextEntry: WorkoutExercise?, exMap: [String: Exercise]) -> some View {
        let unit = appState.weightUnit

        return VStack(spacing: 16) {
            Spacer()
            Text("Rest")
                .font(.title3.weight(.medium))
                .foregroundColor(palette.onSurfaceVariant)

            EverySecond(countingFrom: rest.endDate) { now in
                let remaining = rest.remainingSeconds(at: now)
                let progress = Double(remaining) / Double(max(1, rest.totalSeconds))
                ZStack {
                    Circle()
                        .stroke(palette.surfaceContainerHighest, lineWidth: 10)
                        .frame(width: 224, height: 224)
                    Circle()
                        .trim(from: 0, to: CGFloat(min(1, max(0, progress))))
                        .stroke(palette.primary, style: StrokeStyle(lineWidth: 10, lineCap: .round))
                        .rotationEffect(.degrees(-90))
                        .frame(width: 224, height: 224)
                        .animation(.linear(duration: 0.4), value: remaining)

                    Text(WeightFormatter.formatDuration(Int64(remaining)))
                        .font(.system(size: 52, weight: .bold).monospacedDigit())
                        .foregroundColor(palette.onSurface)
                }
            }
            .padding(.vertical, 8)

            if let entry = nextEntry,
               let nextSet = entry.orderedSets.first(where: { !$0.completed }),
               let ex = exMap[entry.exerciseId] {
                let prev = appState.previousSets(for: entry.exerciseId, in: workout)
                let idx = entry.orderedSets.firstIndex(where: { $0.id == nextSet.id }) ?? 0
                let suggestion = SetFill.fill(set: nextSet, placeholder: SetFill.placeholder(index: idx, sets: entry.orderedSets, previous: prev), track: ex.trackType)
                VStack(spacing: 3) {
                    Text("Up next")
                        .font(.subheadline)
                        .foregroundColor(palette.onSurfaceVariant)
                    Text(ex.displayName)
                        .font(.title3.weight(.bold))
                        .foregroundColor(palette.onSurface)
                        .multilineTextAlignment(.center)
                    Text(ex.equipmentLabel)
                        .font(.subheadline)
                        .foregroundColor(palette.onSurfaceVariant)
                    if !SetFill.isBlank(suggestion) {
                        Text(Fmt.setText(suggestion, track: ex.trackType, unit: unit))
                            .font(.body.weight(.semibold).monospacedDigit())
                            .foregroundColor(palette.primary)
                            .padding(.top, 2)
                    }
                }
            }

            HStack(spacing: 12) {
                Button("-15s") { appState.adjustRestTimer(by: -15) }
                    .buttonStyle(.bordered)
                Button("+15s") { appState.adjustRestTimer(by: 15) }
                    .buttonStyle(.bordered)
                Button("Skip rest") { appState.stopRestTimer() }
                    .buttonStyle(.borderedProminent)
            }
            .padding(.top, 12)

            Spacer()
        }
        .padding(24)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(palette.background)
    }

    // MARK: - All Sets Done State

    private func finishedStateView(entries: [WorkoutExercise]) -> some View {
        VStack(spacing: 12) {
            Spacer()
            Image(systemName: entries.isEmpty ? "dumbbell.fill" : "checkmark.circle.fill")
                .font(.system(size: 56))
                .foregroundColor(palette.primary)
            Text(entries.isEmpty ? "Add your first exercise" : "All sets done")
                .font(.title2.weight(.bold))
                .foregroundColor(palette.onSurface)
            Text(entries.isEmpty
                 ? "Its sets show up here one at a time."
                 : "Add another set, an exercise, or finish the workout.")
                .font(.subheadline)
                .foregroundColor(palette.onSurfaceVariant)
                .multilineTextAlignment(.center)

            HStack(spacing: 12) {
                if let last = entries.last {
                    Button("Add set") { appState.addSet(entryId: last.id) }
                        .buttonStyle(.bordered)
                }
                Button("Add exercise", action: onAddExercise)
                    .buttonStyle(.bordered)
            }
            .padding(.top, 8)

            if !entries.isEmpty {
                Button {
                    onFinish()
                } label: {
                    Text("Finish workout")
                        .font(.headline)
                        .foregroundColor(palette.onPrimary)
                        .padding(.horizontal, 28)
                        .padding(.vertical, 12)
                        .background(palette.primary)
                        .clipShape(Capsule())
                }
                .padding(.top, 6)
            }

            Spacer()
        }
        .padding(24)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(palette.background)
    }

    // MARK: - Current Set Logging

    private func activeSetView(
        entry: WorkoutExercise,
        entries: [WorkoutExercise],
        marks: [SupersetMark?],
        currentMark: SupersetMark?,
        exMap: [String: Exercise]
    ) -> some View {
        let exercise = exMap[entry.exerciseId]
        let track = exercise?.trackType ?? .weightReps
        let unit = appState.weightUnit
        let ordered = entry.orderedSets
        let set = ordered.first { !$0.completed } ?? ordered.first ?? WorkoutSet(position: 0)
        let setIndex = ordered.firstIndex(where: { $0.id == set.id }) ?? 0
        let prevSets = appState.previousSets(for: entry.exerciseId, in: workout)
        let prev = SetFill.previousSet(index: setIndex, sets: ordered, previous: prevSets)
        let ph = SetFill.placeholder(index: setIndex, sets: ordered, previous: prevSets)
        let shown = SetFill.fill(set: set, placeholder: ph, track: track)
        let weightSuggested = set.weightKg == 0 && shown.weightKg != 0
        let repsSuggested = track == .duration ? (set.durationSec == 0 && shown.durationSec != 0) : (set.reps == 0 && shown.reps != 0)
        let canPlates = exercise?.equipment.supportsPlateView == true

        let weightSteps = appState.settings.weightSteps.isEmpty ? StepSizes.defaultWeight(unit) : appState.settings.weightSteps
        let secondSteps = appState.settings.secondSteps.isEmpty ? StepSizes.defaultSeconds : appState.settings.secondSteps
        let wStep = weightSteps[weightStepIdx % weightSteps.count]
        let sStep = secondSteps[secondStepIdx % secondSteps.count]

        let timerHere = track == .duration && appState.stopwatch?.setId == set.id
        let timerTarget = timerHere ? (appState.stopwatch?.targetSec ?? 0) : 0
        let pinnedStats = appState.settings.pinFocusStats

        return VStack(spacing: 0) {
            // Top bar: exercise switcher chip strip + 34pt 1RM Calc + 34pt Pin Stats
            VStack(spacing: 8) {
                HStack(spacing: 8) {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(Array(entries.enumerated()), id: \.element.id) { idx, e in
                                let isDone = e.sets.allSatisfy(\.completed)
                                let isSelected = e.id == entry.id
                                let ex = exMap[e.exerciseId]
                                let name = ex?.displayName ?? "Exercise"
                                let mark = marks[idx]
                                Button {
                                    if !isDone { pinnedEntryId = e.id }
                                } label: {
                                    HStack(spacing: 4) {
                                        if let m = mark {
                                            Image(systemName: "link")
                                                .font(.caption2.weight(.bold))
                                                .foregroundColor(SupersetColors.color(slot: m.slot, palette: palette))
                                        }
                                        Text(name)
                                            .font(.caption.weight(isSelected ? .bold : .medium))
                                            .lineLimit(1)
                                    }
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 7)
                                    .background(isSelected ? palette.primaryContainer : palette.surfaceContainer)
                                    .foregroundColor(isDone ? palette.outline : (isSelected ? palette.onPrimaryContainer : palette.onSurface))
                                    .clipShape(RoundedRectangle(cornerRadius: 8))
                                    .overlay(
                                        RoundedRectangle(cornerRadius: 8)
                                            .stroke(isSelected ? palette.primary : palette.outlineVariant, lineWidth: 1)
                                    )
                                }
                                .buttonStyle(.plain)
                                .disabled(isDone)
                            }
                        }
                    }

                    // Compact 34pt 1RM Calculator button
                    Button {
                        onOpenOneRmSheet(shown.weightKg, shown.reps)
                    } label: {
                        Image(systemName: "function")
                            .font(.system(size: 15, weight: .semibold))
                            .foregroundColor(palette.onSurfaceVariant)
                            .frame(width: 34, height: 34)
                            .background(palette.surfaceContainer)
                            .clipShape(RoundedRectangle(cornerRadius: 8))
                            .overlay(RoundedRectangle(cornerRadius: 8).stroke(palette.outlineVariant, lineWidth: 1))
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("1RM calculator")

                    // Compact 34pt Pin Stats button
                    Button {
                        appState.updateSettings { $0.pinFocusStats.toggle() }
                    } label: {
                        Image(systemName: pinnedStats ? "pin.fill" : "pin")
                            .font(.system(size: 15, weight: .semibold))
                            .foregroundColor(pinnedStats ? palette.onPrimaryContainer : palette.onSurfaceVariant)
                            .frame(width: 34, height: 34)
                            .background(pinnedStats ? palette.primaryContainer : palette.surfaceContainer)
                            .clipShape(RoundedRectangle(cornerRadius: 8))
                            .overlay(RoundedRectangle(cornerRadius: 8).stroke(pinnedStats ? Color.clear : palette.outlineVariant, lineWidth: 1))
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(pinnedStats ? "Unpin workout totals" : "Pin workout totals")
                }

                if pinnedStats {
                    WorkoutStatsBar(workout: workout, pinned: true, showPinButton: false) {}
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 6)

            // Main scrollable Focus body
            ScrollView {
                VStack(spacing: 16) {
                    // Header
                    VStack(spacing: 4) {
                        if let m = currentMark {
                            Text("SUPERSET · \(m.position) of \(m.size)")
                                .font(.caption.weight(.bold))
                                .foregroundColor(SupersetColors.color(slot: m.slot, palette: palette))
                        }

                        Button {
                            if let ex = exercise { onOpenExercise(ex.id) }
                        } label: {
                            VStack(spacing: 2) {
                                Text(exercise?.displayName ?? "Exercise")
                                    .font(.title2.weight(.bold))
                                    .foregroundColor(palette.primary)
                                    .multilineTextAlignment(.center)
                                if let ex = exercise {
                                    Text(ex.equipmentLabel)
                                        .font(.subheadline)
                                        .foregroundColor(palette.onSurfaceVariant)
                                }
                            }
                        }
                        .buttonStyle(.plain)

                        if let tmKg = entry.trainingMaxKg {
                            Button {
                                onEditTrainingMax(entry)
                            } label: {
                                HStack(spacing: 4) {
                                    Image(systemName: "slider.horizontal.3").font(.caption2)
                                    Text(tmKg > 0 ? "TM: \(WeightFormatter.formatKg(tmKg, unit: unit)) \(unit.label)" : "Set Training Max")
                                        .font(.caption.weight(.semibold))
                                }
                                .foregroundColor(palette.onSecondaryContainer)
                                .padding(.horizontal, 10)
                                .padding(.vertical, 5)
                                .background(palette.secondaryContainer)
                                .clipShape(RoundedRectangle(cornerRadius: 8))
                            }
                            .buttonStyle(.plain)
                        }

                        if !entry.notes.isEmpty {
                            Text(entry.notes)
                                .font(.caption)
                                .italic()
                                .foregroundColor(palette.onSurfaceVariant)
                                .multilineTextAlignment(.center)
                        }

                        Text(setTypeSubtitle(set: set, ordered: ordered, setIndex: setIndex))
                            .font(.subheadline.weight(set.type == .normal ? .regular : .semibold))
                            .foregroundColor(set.type == .normal ? palette.onSurfaceVariant : Fmt.setTypeColor(set.type, palette: palette))

                        if let prev = prev {
                            Button("Last time \(Fmt.setText(prev, track: track, unit: unit)) · tap to use") {
                                appState.updateSet(entryId: entry.id, updated: SetFill.take(set: set, from: prev, track: track))
                            }
                            .font(.caption.weight(.medium))
                            .foregroundColor(palette.primary)
                        }
                    }

                    // Weight Stepper
                    if track != .duration {
                        bigStepper(
                            value: (shown.weightKg == 0 && track == .bodyweightReps) ? "BW" : WeightFormatter.formatKg(shown.weightKg, unit: unit),
                            suggested: weightSuggested,
                            unitLabel: track == .bodyweightReps ? "+ \(unit.label)" : unit.label,
                            stepLabel: "±\(StepSizes.label(wStep))",
                            enabled: true,
                            onMinus: {
                                let cur = unit.fromKg(shown.weightKg)
                                let next = max(0, ((cur - wStep) * 100).rounded() / 100.0)
                                var updated = set
                                updated.weightKg = unit.toKg(next)
                                appState.updateSet(entryId: entry.id, updated: updated)
                            },
                            onPlus: {
                                let cur = unit.fromKg(shown.weightKg)
                                let next = max(0, ((cur + wStep) * 100).rounded() / 100.0)
                                var updated = set
                                updated.weightKg = unit.toKg(next)
                                appState.updateSet(entryId: entry.id, updated: updated)
                            },
                            onTapValue: {
                                exactInputText = WeightFormatter.formatKg(shown.weightKg, unit: unit)
                                exactInputTarget = .weight
                            },
                            onCycleStep: {
                                weightStepIdx = StepSizes.next(index: weightStepIdx, size: weightSteps.count)
                            },
                            trailing: canPlates ? AnyView(
                                Button {
                                    onOpenPlates(entry, set)
                                } label: {
                                    Image(systemName: "scalemass.fill")
                                        .font(.caption.weight(.semibold))
                                        .foregroundColor(palette.onSecondaryContainer)
                                        .frame(width: 34, height: 30)
                                        .background(palette.secondaryContainer)
                                        .clipShape(Capsule())
                                }
                                .buttonStyle(.plain)
                            ) : nil
                        )
                    }

                    // Reps or Duration Stepper (with inline stopwatch for timed sets)
                    bigStepper(
                        value: track == .duration ? "\(shown.durationSec)" : "\(shown.reps)",
                        runningValue: timerHere ? { "\(appState.currentStopwatchSeconds(for: set.id))" } : nil,
                        suggested: repsSuggested && !timerHere,
                        unitLabel: timerHere && timerTarget > 0 ? "seconds · aim \(timerTarget)" : (track == .duration ? "seconds" : "reps"),
                        stepLabel: (track == .duration && !timerHere) ? "±\(sStep)s" : nil,
                        enabled: !timerHere,
                        onMinus: {
                            var updated = set
                            if track == .duration { updated.durationSec = max(0, shown.durationSec - sStep) }
                            else { updated.reps = max(0, shown.reps - 1) }
                            appState.updateSet(entryId: entry.id, updated: updated)
                        },
                        onPlus: {
                            var updated = set
                            if track == .duration { updated.durationSec = shown.durationSec + sStep }
                            else { updated.reps = shown.reps + 1 }
                            appState.updateSet(entryId: entry.id, updated: updated)
                        },
                        onTapValue: {
                            guard !timerHere else { return }
                            exactInputText = track == .duration ? "\(shown.durationSec)" : "\(shown.reps)"
                            exactInputTarget = track == .duration ? .seconds : .reps
                        },
                        onCycleStep: {
                            secondStepIdx = StepSizes.next(index: secondStepIdx, size: secondSteps.count)
                        },
                        trailing: track == .duration ? AnyView(
                            Button {
                                if timerHere {
                                    let secs = appState.stopStopwatch()
                                    if secs > 0 {
                                        var updated = set
                                        updated.durationSec = secs
                                        appState.updateSet(entryId: entry.id, updated: updated)
                                    }
                                } else {
                                    appState.startStopwatch(workoutId: workout.id, setId: set.id, targetSec: shown.durationSec)
                                }
                            } label: {
                                HStack(spacing: 4) {
                                    Image(systemName: timerHere ? "stop.fill" : "play.fill")
                                    Text(timerHere ? "Stop" : "Time it")
                                }
                                .font(.caption.weight(.semibold))
                                .foregroundColor(palette.primary)
                                .padding(.horizontal, 10)
                                .padding(.vertical, 6)
                                .background(palette.primaryContainer.opacity(0.6))
                                .clipShape(Capsule())
                            }
                            .buttonStyle(.plain)
                        ) : nil
                    )

                    // 64pt Done button
                    Button {
                        if currentMark != nil { pinnedEntryId = nil }
                        appState.toggleSetCompleted(entryId: entry.id, setId: set.id)
                    } label: {
                        HStack(spacing: 8) {
                            Image(systemName: "checkmark")
                                .font(.title3.weight(.bold))
                            Text("Done")
                                .font(.title3.weight(.semibold))
                        }
                        .foregroundColor(palette.onPrimary)
                        .frame(maxWidth: .infinity)
                        .frame(height: 60)
                        .background(palette.primary)
                        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                    }
                    .buttonStyle(.plain)

                    let finishedSets = ordered.filter(\.completed)
                    if !finishedSets.isEmpty {
                        Text("Done: " + finishedSets.map { Fmt.setText($0, track: track, unit: unit) }.joined(separator: "   "))
                            .font(.caption.monospacedDigit())
                            .foregroundColor(palette.onSurfaceVariant)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }

                    // Action row
                    HStack(spacing: 8) {
                        Button("+ Warm-up") { appState.addSet(entryId: entry.id, type: .warmup) }
                        Spacer()
                        Button("+ Set") { appState.addSet(entryId: entry.id, type: .normal) }
                        Spacer()
                        Button("Replace") { onReplaceExercise(entry.id) }
                        Spacer()
                        Button("+ Exercise", action: onAddExercise)
                    }
                    .font(.subheadline.weight(.medium))
                    .foregroundColor(palette.primary)
                    .padding(.top, 4)
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 8)
                .padding(.bottom, 60)
            }
        }
        .background(palette.background)
        .alert(
            exactInputTarget == .weight ? "Weight (\(unit.label))" : (exactInputTarget == .seconds ? "Seconds" : "Reps"),
            isPresented: Binding(get: { exactInputTarget != nil }, set: { if !$0 { exactInputTarget = nil } })
        ) {
            TextField("Value", text: $exactInputText)
                .keyboardType(exactInputTarget == .weight ? .decimalPad : .numberPad)
            Button("Set") {
                if let val = Limits.number(exactInputText) {
                    var updated = set
                    switch exactInputTarget {
                    case .weight: updated.weightKg = unit.toKg(max(0, val))
                    case .seconds: updated.durationSec = Limits.whole(val, max: Limits.maxSeconds)
                    case .reps: updated.reps = Limits.whole(val, max: Limits.maxReps)
                    case .none: break
                    }
                    appState.updateSet(entryId: entry.id, updated: updated)
                }
                exactInputTarget = nil
            }
            Button("Cancel", role: .cancel) { exactInputTarget = nil }
        }
    }

    private func setTypeSubtitle(set: WorkoutSet, ordered: [WorkoutSet], setIndex: Int) -> String {
        let base: String
        switch set.type {
        case .warmup:
            let wIdx = ordered.prefix(setIndex + 1).filter { $0.type == .warmup }.count
            let wTotal = ordered.filter { $0.type == .warmup }.count
            base = "Warm-up set (\(wIdx) of \(wTotal))"
        case .drop: base = "Drop set"
        case .failure: base = "To failure"
        case .normal:
            let workIdx = ordered.prefix(setIndex + 1).filter { $0.type != .warmup }.count
            let totalWork = ordered.filter { $0.type != .warmup }.count
            base = "Set \(workIdx) of \(totalWork)"
        }
        if set.isTrainingWeight { return "Training Weight · \(base)" }
        if let pct = set.trainingWeightPercent { return "\(base) · \(WeightFormatter.format(pct))% TW" }
        return base
    }

    private func bigStepper(
        value: String,
        runningValue: (() -> String)? = nil,
        suggested: Bool,
        unitLabel: String,
        stepLabel: String?,
        enabled: Bool,
        onMinus: @escaping () -> Void,
        onPlus: @escaping () -> Void,
        onTapValue: @escaping () -> Void,
        onCycleStep: @escaping () -> Void,
        trailing: AnyView?
    ) -> some View {
        HStack {
            Button(action: onMinus) {
                Image(systemName: "minus")
                    .font(.title2.weight(.bold))
                    .foregroundColor(enabled ? palette.onSecondaryContainer : palette.outline)
                    .frame(width: 60, height: 60)
                    .background(palette.secondaryContainer.opacity(enabled ? 1 : 0.4))
                    .clipShape(Circle())
            }
            .disabled(!enabled)
            .buttonStyle(.plain)
            .accessibilityLabel("Less, \(unitLabel)")

            Spacer()

            VStack(spacing: 4) {
                Button(action: onTapValue) {
                    Group {
                        if let runningValue {
                            EverySecond(countingFrom: Date()) { _ in Text(runningValue()) }
                        } else {
                            Text(value)
                        }
                    }
                    .font(.system(size: 48, weight: .bold).monospacedDigit())
                    .foregroundColor(suggested ? palette.onSurface.opacity(0.45) : palette.onSurface)
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
                }
                .buttonStyle(.plain)
                .accessibilityHint("Type a number")

                HStack(spacing: 8) {
                    Text(unitLabel)
                        .font(.subheadline)
                        .foregroundColor(palette.onSurfaceVariant)
                    if let stepLabel = stepLabel {
                        Button(action: onCycleStep) {
                            Text(stepLabel)
                                .font(.caption.weight(.semibold).monospacedDigit())
                                .foregroundColor(palette.onSurfaceVariant)
                                .padding(.horizontal, 10)
                                .padding(.vertical, 4)
                                .overlay(Capsule().stroke(palette.outlineVariant, lineWidth: 1))
                        }
                        .buttonStyle(.plain)
                    }
                    if let trailing = trailing { trailing }
                }
            }

            Spacer()

            Button(action: onPlus) {
                Image(systemName: "plus")
                    .font(.title2.weight(.bold))
                    .foregroundColor(enabled ? palette.onSecondaryContainer : palette.outline)
                    .frame(width: 60, height: 60)
                    .background(palette.secondaryContainer.opacity(enabled ? 1 : 0.4))
                    .clipShape(Circle())
            }
            .disabled(!enabled)
            .buttonStyle(.plain)
            .accessibilityLabel("More, \(unitLabel)")
        }
        .padding(.vertical, 4)
    }
}
