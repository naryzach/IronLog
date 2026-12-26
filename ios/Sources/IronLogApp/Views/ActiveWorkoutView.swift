import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

// MARK: - Pinnable Workout Stats Bar

public struct WorkoutStatsBar: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette
    let workout: Workout
    let pinned: Bool
    let showPinButton: Bool
    let onTogglePin: () -> Void

    public var body: some View {
        HStack(spacing: 8) {
            EverySecond(countingFrom: workout.startedAt) { now in
                StatTile("Duration", value: workout.runningTime(at: now))
            }
            StatTile("Volume", value: WeightFormatter.formatVolume(workout.totalVolumeKg, unit: appState.weightUnit))
            StatTile("Sets", value: "\(workout.completedSetsCount)")
            if showPinButton {
                Button(action: onTogglePin) {
                    Image(systemName: pinned ? "pin.fill" : "pin")
                        .font(.caption.weight(.bold))
                        .foregroundColor(pinned ? palette.onPrimaryContainer : palette.onSurfaceVariant)
                        .frame(width: 32, height: 52)
                        .background(pinned ? palette.primaryContainer : palette.surfaceContainer)
                        .clipShape(RoundedRectangle(cornerRadius: palette.cardCornerRadius))
                        .overlay(
                            RoundedRectangle(cornerRadius: palette.cardCornerRadius)
                                .stroke(palette.isClean && !pinned ? palette.outlineVariant : Color.clear, lineWidth: 1)
                        )
                }
                .buttonStyle(.plain)
                .accessibilityLabel(pinned ? "Unpin workout totals" : "Pin workout totals")
            }
        }
    }
}

// MARK: - Active Workout View (Table + Focus Mode + Supersets + 1RM + RestBar)

public struct ActiveWorkoutView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette

    @State private var showingPicker: Bool = false
    @State private var replacingEntryId: String? = nil
    @State private var isReordering: Bool = false
    @State private var showingRenameAlert: Bool = false
    @State private var renameText: String = ""
    @State private var showingSaveRoutineAlert: Bool = false
    @State private var routineNameText: String = ""
    @State private var showingConfirmFinish: Bool = false
    @State private var showingConfirmDiscard: Bool = false
    @State private var showingOneRmSheet: Bool = false
    @State private var oneRmSeed: (weightKg: Double, reps: Int) = (0, 5)
    @State private var plateSheetTarget: (exercise: Exercise, entryId: String, set: WorkoutSet)? = nil
    @State private var tmEditTarget: WorkoutExercise? = nil
    @State private var tmInputText: String = ""
    @State private var inspectExerciseId: String? = nil
    @State private var undoDeleted: (entryId: String, set: WorkoutSet, index: Int)? = nil
    @State private var showingEquipment: Bool = false
    @State private var wantsEquipment: Bool = false

    public init() {}

    public var body: some View {
        NavigationStack {
            Group {
                if let workout = appState.activeWorkout {
                    workoutContent(workout)
                } else {
                    EmptyView()
                }
            }
            .background(palette.background.ignoresSafeArea())
            .keyboardDone()
            .onAppear { appState.syncIdleTimer() }
            .onDisappear { appState.syncIdleTimer() }
            .sheet(isPresented: $showingPicker) {
                ExercisePickerSheet(
                    multiSelect: replacingEntryId == nil,
                    onPick: { ids, asSuperset in
                        if let rep = replacingEntryId, let first = ids.first {
                            appState.replaceExercise(entryId: rep, with: first)
                            replacingEntryId = nil
                        } else {
                            appState.addExercisesToActiveWorkout(ids, asSuperset: asSuperset)
                        }
                        showingPicker = false
                    }
                )
                .environmentObject(appState)
                .environment(\.ironLogPalette, palette)
            }
            .sheet(isPresented: $showingOneRmSheet) {
                OneRmCalculatorSheet(
                    unit: appState.weightUnit,
                    defaultFormula: appState.settings.oneRmFormula,
                    initialWeightKg: oneRmSeed.weightKg,
                    initialReps: oneRmSeed.reps
                )
                .environment(\.ironLogPalette, palette)
            }
            .sheet(isPresented: Binding(
                get: { plateSheetTarget != nil },
                set: { if !$0 { plateSheetTarget = nil } }
            ), onDismiss: {
                if wantsEquipment {
                    wantsEquipment = false
                    showingEquipment = true
                }
            }) {
                if let t = plateSheetTarget {
                    PlateCalculatorSheet(
                        exercise: t.exercise,
                        weightKg: t.set.weightKg,
                        onApplyWeightKg: { kg in
                            var updated = t.set
                            updated.weightKg = kg
                            appState.updateSet(entryId: t.entryId, updated: updated)
                        },
                        onEditEquipment: { wantsEquipment = true }
                    )
                    .environmentObject(appState)
                    .environment(\.ironLogPalette, palette)
                }
            }
            .sheet(isPresented: $showingEquipment) {
                NavigationStack {
                    EquipmentView()
                        .toolbar {
                            ToolbarItem(placement: .confirmationAction) { Button("Done") { showingEquipment = false } }
                        }
                }
                .environmentObject(appState)
                .environment(\.ironLogPalette, palette)
            }
            .sheet(item: Binding(
                get: { inspectExerciseId.flatMap { appState.exercisesById[$0] } },
                set: { if $0 == nil { inspectExerciseId = nil } }
            )) { ex in
                NavigationStack {
                    ExerciseDetailView(exercise: ex)
                        .toolbar {
                            ToolbarItem(placement: .confirmationAction) { Button("Done") { inspectExerciseId = nil } }
                        }
                }
                .environmentObject(appState)
                .environment(\.ironLogPalette, palette)
            }
            .alert("Rename workout", isPresented: $showingRenameAlert) {
                TextField("Workout name", text: $renameText)
                Button("Save") {
                    let trimmed = renameText.trimmingCharacters(in: .whitespacesAndNewlines)
                    if !trimmed.isEmpty { appState.mutateActiveWorkout { $0.name = trimmed } }
                }
                Button("Cancel", role: .cancel) {}
            }
            .alert("Save as routine", isPresented: $showingSaveRoutineAlert) {
                TextField("Routine name", text: $routineNameText)
                Button("Save") {
                    if let w = appState.activeWorkout {
                        _ = appState.saveWorkoutAsRoutine(w, name: routineNameText.trimmingCharacters(in: .whitespacesAndNewlines))
                    }
                }
                Button("Cancel", role: .cancel) {}
            }
            .alert("Training Max (\(appState.weightUnit.label))", isPresented: Binding(
                get: { tmEditTarget != nil },
                set: { if !$0 { tmEditTarget = nil } }
            )) {
                TextField("Weight", text: $tmInputText).keyboardType(.decimalPad)
                Button("Save") {
                    if let entry = tmEditTarget,
                       let val = Limits.number(tmInputText), val > 0 {
                        appState.updateTrainingMax(entryId: entry.id, newTmKg: appState.weightUnit.toKg(val))
                    }
                    tmEditTarget = nil
                }
                Button("Cancel", role: .cancel) { tmEditTarget = nil }
            }
            .alert("Finish workout?", isPresented: $showingConfirmFinish) {
                if (appState.activeWorkout?.unfinishedSetsCount ?? 0) > 0 {
                    Button("Mark all done") { appState.finishActiveWorkout(completeAll: true) }
                    Button("Discard unfinished", role: .destructive) { appState.finishActiveWorkout() }
                    Button("Keep going", role: .cancel) {}
                } else {
                    Button("Finish") { appState.finishActiveWorkout() }
                    Button("Cancel", role: .cancel) {}
                }
            } message: {
                let unfinished = appState.activeWorkout?.unfinishedSetsCount ?? 0
                let done = appState.activeWorkout?.completedSetsCount ?? 0
                if unfinished == 0 {
                    Text(done > 0 ? "It is saved to your history." : "There is nothing in it, so it is not saved.")
                } else {
                    Text("\(WeightFormatter.count(unfinished, "set")) \(unfinished == 1 ? "is" : "are") not ticked off yet."
                         + (done == 0 ? " If you discard \(unfinished == 1 ? "it" : "them"), nothing is saved." : ""))
                }
            }
            .alert("Discard workout?", isPresented: $showingConfirmDiscard) {
                Button("Discard", role: .destructive) { appState.discardActiveWorkout() }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("This workout and all sets logged in it will be deleted.")
            }
        }
    }

    @ViewBuilder
    private func workoutContent(_ workout: Workout) -> some View {
        let exMap = appState.exercisesById
        let bests = Analytics.exerciseBests(
            excludingWorkoutId: workout.id,
            records: appState.allSetRecords,
            formula: appState.settings.oneRmFormula
        )
        let nextSetSeed = nextUncompletedSetSeed(for: workout, exMap: exMap)

        ZStack(alignment: .bottom) {
            VStack(spacing: 0) {
                // Top App Bar
                topBar(workout, nextSetSeed: nextSetSeed)

                if appState.settings.focusMode {
                    FocusView(
                        workout: workout,
                        onOpenExercise: { inspectExerciseId = $0 },
                        onReplaceExercise: { id in replacingEntryId = id; showingPicker = true },
                        onAddExercise: { replacingEntryId = nil; showingPicker = true },
                        onOpenPlates: { entry, set in
                            if let ex = exMap[entry.exerciseId] {
                                plateSheetTarget = (ex, entry.id, set)
                            }
                        },
                        onEditTrainingMax: { entry in
                            tmEditTarget = entry
                            tmInputText = (entry.trainingMaxKg ?? 0) > 0 ? WeightFormatter.formatKg(entry.trainingMaxKg!, unit: appState.weightUnit) : ""
                        },
                        onOpenOneRmSheet: { wKg, reps in
                            oneRmSeed = (wKg, reps)
                            showingOneRmSheet = true
                        },
                        onFinish: { handleFinishTap(workout) }
                    )
                } else {
                    tableWorkoutView(workout, exMap: exMap, bests: bests, nextSetSeed: nextSetSeed)
                }
            }

            // Floating Undo Toast + Dark Floating Rest Bar (in Table View)
            VStack(spacing: 8) {
                if let undo = undoDeleted {
                    HStack {
                        Text("Set deleted")
                            .font(.subheadline.weight(.medium))
                            .foregroundColor(palette.inverseOnSurface)
                        Spacer()
                        Button("Undo") {
                            appState.restoreDeletedSet(entryId: undo.entryId, set: undo.set, index: undo.index)
                            undoDeleted = nil
                        }
                        .font(.subheadline.weight(.bold))
                        .foregroundColor(palette.primary)
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 12)
                    .background(palette.inverseSurface)
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                    .shadow(radius: 6)
                    .padding(.horizontal, 16)
                    .task(id: undo.set.id) {
                        try? await Task.sleep(nanoseconds: 5_000_000_000)
                        if !Task.isCancelled { undoDeleted = nil }
                    }
                }

                if !appState.settings.focusMode, let rest = appState.restTimer {
                    restBarView(rest)
                        .padding(.horizontal, 16)
                }
            }
            .padding(.bottom, 12)
        }
    }

    private func topBar(_ workout: Workout, nextSetSeed: (key: String, weightKg: Double, reps: Int)) -> some View {
        HStack(spacing: 8) {
            // Non-blocking minimize button
            Button {
                appState.minimizeActiveWorkout()
            } label: {
                Image(systemName: "chevron.down")
                    .font(.body.weight(.semibold))
                    .foregroundColor(palette.onSurface)
                    .frame(width: 36, height: 36)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Minimize workout")

            Button {
                renameText = workout.name
                showingRenameAlert = true
            } label: {
                Text(workout.name)
                    .font(.headline.weight(.bold))
                    .foregroundColor(palette.onSurface)
                    .lineLimit(1)
            }
            .buttonStyle(.plain)

            Spacer()

            // Compact Focus Mode toggle
            Button {
                appState.updateSettings { $0.focusMode.toggle() }
            } label: {
                HStack(spacing: 4) {
                    Image(systemName: appState.settings.focusMode ? "list.bullet.rectangle" : "scope")
                        .font(.caption.weight(.bold))
                    Text(appState.settings.focusMode ? "Table" : "Focus")
                        .font(.caption.weight(.semibold))
                }
                .foregroundColor(appState.settings.focusMode ? palette.onPrimaryContainer : palette.onSurfaceVariant)
                .padding(.horizontal, 10)
                .padding(.vertical, 6)
                .background(appState.settings.focusMode ? palette.primaryContainer : palette.surfaceContainer)
                .clipShape(Capsule())
                .overlay(Capsule().stroke(appState.settings.focusMode ? Color.clear : palette.outlineVariant, lineWidth: 1))
            }
            .buttonStyle(.plain)

            // Finish button
            Button {
                handleFinishTap(workout)
            } label: {
                Text("Finish")
                    .font(.subheadline.weight(.bold))
                    .foregroundColor(palette.onPrimary)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 7)
                    .background(palette.primary)
                    .clipShape(Capsule())
            }
            .buttonStyle(.plain)

            // More menu
            Menu {
                Button {
                    oneRmSeed = (nextSetSeed.weightKg, nextSetSeed.reps)
                    showingOneRmSheet = true
                } label: {
                    Label("1RM Calculator", systemImage: "function")
                }
                Button {
                    withAnimation { isReordering.toggle() }
                } label: {
                    Label(isReordering ? "Done reordering" : "Reorder exercises", systemImage: "arrow.up.arrow.down")
                }
                Button {
                    renameText = workout.name
                    showingRenameAlert = true
                } label: {
                    Label("Rename workout", systemImage: "pencil")
                }
                Button {
                    routineNameText = workout.name
                    showingSaveRoutineAlert = true
                } label: {
                    Label("Save as routine", systemImage: "bookmark.fill")
                }
                Divider()
                Button(role: .destructive) {
                    showingConfirmDiscard = true
                } label: {
                    Label("Discard workout", systemImage: "trash")
                }
            } label: {
                Image(systemName: "ellipsis.circle")
                    .font(.title3)
                    .foregroundColor(palette.onSurfaceVariant)
                    .frame(width: 32, height: 36)
            }
            .accessibilityLabel("Workout options")
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 10)
        .background(palette.background)
    }

    private func handleFinishTap(_ workout: Workout) {
        Keyboard.close()
        if appState.settings.confirmFinishWorkout || workout.unfinishedSetsCount > 0 || workout.completedSetsCount == 0 {
            showingConfirmFinish = true
        } else {
            appState.finishActiveWorkout()
        }
    }

    private func nextUncompletedSetSeed(for workout: Workout, exMap: [String: Exercise]) -> (key: String, weightKg: Double, reps: Int) {
        for entry in workout.orderedExercises {
            let ex = exMap[entry.exerciseId]
            let prev = appState.previousSets(for: entry.exerciseId, in: workout)
            let ordered = entry.orderedSets
            if let idx = ordered.firstIndex(where: { !$0.completed }) {
                let s = ordered[idx]
                let filled = SetFill.fill(set: s, placeholder: SetFill.placeholder(index: idx, sets: ordered, previous: prev), track: ex?.trackType)
                return ("\(entry.id)-\(s.id)", filled.weightKg, filled.reps > 0 ? filled.reps : 5)
            }
        }
        return ("none", 0, 5)
    }

    // MARK: - Table View

    @ViewBuilder
    private func tableWorkoutView(
        _ workout: Workout,
        exMap: [String: Exercise],
        bests: [String: ExerciseBest],
        nextSetSeed: (key: String, weightKg: Double, reps: Int)
    ) -> some View {
        let entries = workout.orderedExercises
        let marks = SupersetMarks.ofExercises(entries)

        VStack(spacing: 0) {
            if appState.settings.pinWorkoutStats {
                WorkoutStatsBar(workout: workout, pinned: true, showPinButton: true) {
                    appState.updateSettings { $0.pinWorkoutStats = false }
                }
                .padding(.horizontal, 12)
                .padding(.bottom, 8)
            }

            if isReordering {
                // Collapse-on-drag / reorder mode: compact numbered cards!
                VStack(spacing: 6) {
                    HStack {
                        Text("Drag handles to reorder exercises")
                            .font(.caption.weight(.semibold))
                            .foregroundColor(palette.primary)
                        Spacer()
                        Button("Done") { withAnimation { isReordering = false } }
                            .font(.subheadline.weight(.bold))
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 6)

                    List {
                        ForEach(Array(entries.enumerated()), id: \.element.id) { idx, entry in
                            let ex = exMap[entry.exerciseId]
                            HStack(spacing: 10) {
                                Text("\(idx + 1).")
                                    .font(.subheadline.weight(.bold).monospacedDigit())
                                    .foregroundColor(palette.primary)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(ex?.displayName ?? "Unknown exercise")
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundColor(palette.onSurface)
                                    Text("\(ex?.equipmentLabel ?? "") · \(WeightFormatter.count(entry.sets.count, "set"))")
                                        .font(.caption)
                                        .foregroundColor(palette.onSurfaceVariant)
                                }
                                Spacer()
                            }
                            .listRowBackground(palette.surfaceContainerLow)
                        }
                        .onMove { src, dst in
                            appState.moveExercises(from: src, to: dst)
                        }
                    }
                    .environment(\.editMode, .constant(.active))
                    .listStyle(.plain)
                    .scrollContentBackground(.hidden)
                }
            } else {
                ScrollView {
                    LazyVStack(spacing: 12) {
                        if !appState.settings.pinWorkoutStats {
                            WorkoutStatsBar(workout: workout, pinned: false, showPinButton: true) {
                                appState.updateSettings { $0.pinWorkoutStats = true }
                            }
                        }

                        ForEach(Array(entries.enumerated()), id: \.element.id) { idx, entry in
                            WorkoutExerciseCard(
                                index: idx,
                                totalCount: entries.count,
                                workout: workout,
                                entry: entry,
                                exercise: exMap[entry.exerciseId],
                                supersetMark: marks[idx],
                                best: bests[entry.exerciseId],
                                onOpenExercise: { inspectExerciseId = entry.exerciseId },
                                onEditTrainingMax: {
                                    tmEditTarget = entry
                                    tmInputText = (entry.trainingMaxKg ?? 0) > 0 ? WeightFormatter.formatKg(entry.trainingMaxKg!, unit: appState.weightUnit) : ""
                                },
                                onReplace: { replacingEntryId = entry.id; showingPicker = true },
                                onReorderMode: { withAnimation { isReordering = true } },
                                onOpenPlates: { set in
                                    if let ex = exMap[entry.exerciseId] {
                                        plateSheetTarget = (ex, entry.id, set)
                                    }
                                },
                                onDeleteSet: { set in
                                    if let deleted = appState.deleteSet(entryId: entry.id, setId: set.id) {
                                        undoDeleted = deleted
                                    }
                                }
                            )
                        }

                        // Add Exercise button
                        Button {
                            replacingEntryId = nil
                            showingPicker = true
                        } label: {
                            HStack(spacing: 6) {
                                Image(systemName: "plus")
                                Text("Add exercise").fontWeight(.semibold)
                            }
                            .foregroundColor(palette.primary)
                            .frame(maxWidth: .infinity)
                            .frame(height: 46)
                            .background(palette.surfaceContainerLow)
                            .clipShape(RoundedRectangle(cornerRadius: palette.cardCornerRadius))
                            .overlay(
                                RoundedRectangle(cornerRadius: palette.cardCornerRadius)
                                    .stroke(palette.outlineVariant, lineWidth: 1)
                            )
                        }
                        .buttonStyle(.plain)

                        // Embedded collapsible 1RM Calculator card
                        OneRmCalculatorCard(
                            unit: appState.weightUnit,
                            defaultFormula: appState.settings.oneRmFormula,
                            initialWeightKg: nextSetSeed.weightKg,
                            initialReps: nextSetSeed.reps,
                            seedKey: nextSetSeed.key,
                            forceCollapsed: isReordering
                        )
                    }
                    .padding(.horizontal, 12)
                    .padding(.top, 4)
                    .padding(.bottom, 100)
                }
            }
        }
    }

    // MARK: - Dark Floating Rest Bar

    private func restBarView(_ rest: RestTimerState) -> some View {
        HStack(spacing: 10) {
            Image(systemName: "timer")
                .foregroundColor(palette.inverseOnSurface)
            EverySecond(countingFrom: rest.endDate) { now in
                Text(WeightFormatter.formatDuration(Int64(rest.remainingSeconds(at: now))))
                    .font(.title3.weight(.bold).monospacedDigit())
                    .foregroundColor(palette.inverseOnSurface)
            }
            Spacer()
            Button("-15s") { appState.adjustRestTimer(by: -15) }
                .font(.caption.weight(.bold))
                .foregroundColor(palette.inverseOnSurface)
                .padding(.horizontal, 8)
                .padding(.vertical, 6)
                .background(Color.white.opacity(0.14))
                .clipShape(Capsule())
            Button("+15s") { appState.adjustRestTimer(by: 15) }
                .font(.caption.weight(.bold))
                .foregroundColor(palette.inverseOnSurface)
                .padding(.horizontal, 8)
                .padding(.vertical, 6)
                .background(Color.white.opacity(0.14))
                .clipShape(Capsule())
            Button("Skip") { appState.stopRestTimer() }
                .font(.caption.weight(.bold))
                .foregroundColor(palette.onPrimary)
                .padding(.horizontal, 12)
                .padding(.vertical, 6)
                .background(palette.primary)
                .clipShape(Capsule())
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 10)
        .background(palette.inverseSurface)
        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        .shadow(color: Color.black.opacity(0.28), radius: 8, x: 0, y: 4)
    }
}

// MARK: - Exercise Card inside Active Workout Table

private struct WorkoutExerciseCard: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette

    let index: Int
    let totalCount: Int
    let workout: Workout
    let entry: WorkoutExercise
    let exercise: Exercise?
    let supersetMark: SupersetMark?
    let best: ExerciseBest?
    let onOpenExercise: () -> Void
    let onEditTrainingMax: () -> Void
    let onReplace: () -> Void
    let onReorderMode: () -> Void
    let onOpenPlates: (WorkoutSet) -> Void
    let onDeleteSet: (WorkoutSet) -> Void

    @State private var noteOpen: Bool
    @State private var noteText: String

    init(
        index: Int,
        totalCount: Int,
        workout: Workout,
        entry: WorkoutExercise,
        exercise: Exercise?,
        supersetMark: SupersetMark?,
        best: ExerciseBest?,
        onOpenExercise: @escaping () -> Void,
        onEditTrainingMax: @escaping () -> Void,
        onReplace: @escaping () -> Void,
        onReorderMode: @escaping () -> Void,
        onOpenPlates: @escaping (WorkoutSet) -> Void,
        onDeleteSet: @escaping (WorkoutSet) -> Void
    ) {
        self.index = index
        self.totalCount = totalCount
        self.workout = workout
        self.entry = entry
        self.exercise = exercise
        self.supersetMark = supersetMark
        self.best = best
        self.onOpenExercise = onOpenExercise
        self.onEditTrainingMax = onEditTrainingMax
        self.onReplace = onReplace
        self.onReorderMode = onReorderMode
        self.onOpenPlates = onOpenPlates
        self.onDeleteSet = onDeleteSet
        self._noteOpen = State(initialValue: !entry.notes.isEmpty)
        self._noteText = State(initialValue: entry.notes)
    }

    var body: some View {
        let track = exercise?.trackType ?? .weightReps
        let canPlates = exercise?.equipment.supportsPlateView == true
        let unit = appState.weightUnit
        let prevSets = appState.previousSets(for: entry.exerciseId, in: workout)
        let ordered = entry.orderedSets
        let accent: Color? = supersetMark.map { SupersetColors.color(slot: $0.slot, palette: palette) }
        let cardBg: Color = supersetMark.map { SupersetColors.tintedCardColor(slot: $0.slot, palette: palette) } ?? palette.surfaceContainerLow

        AppCard(containerColor: cardBg, cornerRadius: 20) {
            HStack(spacing: 0) {
                if let accent = accent {
                    Rectangle()
                        .fill(accent)
                        .frame(width: 5)
                }
                VStack(alignment: .leading, spacing: 6) {
                    // Header row
                    HStack(alignment: .top) {
                        Button(action: onOpenExercise) {
                            VStack(alignment: .leading, spacing: 2) {
                                if let m = supersetMark, let accent = accent {
                                    Text("SUPERSET · \(m.position) of \(m.size)")
                                        .font(.caption2.weight(.bold))
                                        .foregroundColor(accent)
                                }
                                Text(exercise?.displayName ?? "Unknown exercise")
                                    .font(.headline.weight(.bold))
                                    .foregroundColor(palette.primary)
                                    .lineLimit(2)
                                if let ex = exercise {
                                    Text(ex.equipmentLabel)
                                        .font(.caption)
                                        .foregroundColor(palette.onSurfaceVariant)
                                }
                            }
                        }
                        .buttonStyle(.plain)

                        Spacer()

                        Menu {
                            Button(action: onOpenExercise) { Label("Exercise info", systemImage: "info.circle") }
                            if entry.trainingMaxKg != nil {
                                Button(action: onEditTrainingMax) { Label("Set Training Max", systemImage: "slider.horizontal.3") }
                            }
                            Button { appState.addSet(entryId: entry.id, type: .warmup) } label: {
                                Label("Add warm-up set", systemImage: "flame")
                            }
                            Button(action: onReplace) { Label("Replace exercise", systemImage: "arrow.left.arrow.right") }
                            if !noteOpen {
                                Button { noteOpen = true } label: { Label("Add note", systemImage: "note.text.badge.plus") }
                            } else {
                                Button {
                                    noteText = ""
                                    noteOpen = false
                                    appState.mutateActiveWorkout { w in
                                        if let i = w.exercises.firstIndex(where: { $0.id == entry.id }) { w.exercises[i].notes = "" }
                                    }
                                } label: { Label("Remove note", systemImage: "note.text") }
                            }
                            if index < totalCount - 1 {
                                Button { appState.joinExerciseWithNext(index: index) } label: {
                                    Label(supersetMark == nil ? "Superset with below" : "Add below to superset", systemImage: "link")
                                }
                            }
                            if supersetMark != nil {
                                Button { appState.leaveSuperset(index: index) } label: {
                                    Label("Remove from superset", systemImage: "link.badge.plus")
                                }
                            }
                            if index > 0 {
                                Button { appState.moveExercise(from: index, delta: -1) } label: { Label("Move up", systemImage: "chevron.up") }
                            }
                            if index < totalCount - 1 {
                                Button { appState.moveExercise(from: index, delta: 1) } label: { Label("Move down", systemImage: "chevron.down") }
                            }
                            Button(action: onReorderMode) { Label("Reorder exercises", systemImage: "arrow.up.arrow.down") }
                            Divider()
                            Button(role: .destructive) { appState.removeExercise(entryId: entry.id) } label: {
                                Label("Remove exercise", systemImage: "trash")
                            }
                        } label: {
                            Image(systemName: "ellipsis")
                                .font(.body)
                                .foregroundColor(palette.onSurfaceVariant)
                                .frame(width: 32, height: 32)
                        }
                        .accessibilityLabel("Options for \(exercise?.displayName ?? "exercise")")
                    }

                    // Training Max chip
                    if let tmKg = entry.trainingMaxKg {
                        Button(action: onEditTrainingMax) {
                            HStack(spacing: 4) {
                                Image(systemName: "slider.horizontal.3").font(.caption2)
                                Text(tmKg > 0 ? "TM: \(WeightFormatter.formatKg(tmKg, unit: unit)) \(unit.label)" : "Set Training Max")
                                    .font(.caption.weight(.semibold))
                            }
                            .foregroundColor(palette.onSecondaryContainer)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 4)
                            .background(palette.secondaryContainer)
                            .clipShape(RoundedRectangle(cornerRadius: 8))
                        }
                        .buttonStyle(.plain)
                    }

                    // Inline exercise note
                    if noteOpen {
                        TextField("Note for this exercise", text: $noteText)
                            .font(.subheadline)
                            .padding(8)
                            .background(palette.surface)
                            .clipShape(RoundedRectangle(cornerRadius: 8))
                            .overlay(RoundedRectangle(cornerRadius: 8).stroke(palette.outlineVariant, lineWidth: 1))
                            .onChange(of: noteText) { val in
                                appState.mutateActiveWorkout { w in
                                    if let i = w.exercises.firstIndex(where: { $0.id == entry.id }) {
                                        w.exercises[i].notes = val
                                    }
                                }
                            }
                    }

                    // Table Header
                    HStack(spacing: 6) {
                        Text("SET").frame(width: 32)
                        Text("PREVIOUS").frame(maxWidth: .infinity)
                        if track != .duration {
                            Text(track == .bodyweightReps ? "+\(unit.label.uppercased())" : unit.label.uppercased())
                                .frame(width: 72)
                        }
                        Text(track == .duration ? "SECONDS" : "REPS")
                            .frame(width: track == .duration ? 104 : 64)
                        Spacer().frame(width: 36)
                    }
                    .font(.caption2.weight(.semibold))
                    .foregroundColor(palette.onSurfaceVariant)
                    .padding(.top, 2)

                    // Set Rows
                    ForEach(Array(ordered.enumerated()), id: \.element.id) { sIdx, set in
                        let workNumber = ordered.prefix(sIdx + 1).filter { $0.type != .warmup }.count
                        let prev = SetFill.previousSet(index: sIdx, sets: ordered, previous: prevSets)
                        let ph = SetFill.placeholder(index: sIdx, sets: ordered, previous: prevSets)
                        let isPr = Analytics.isPersonalRecord(set, best: best, formula: appState.settings.oneRmFormula)

                        WorkoutSetRowView(
                            workoutId: workout.id,
                            entryId: entry.id,
                            position: sIdx + 1,
                            workNumber: workNumber,
                            set: set,
                            previous: prev,
                            placeholder: ph,
                            track: track,
                            unit: unit,
                            isPr: isPr,
                            canPlates: canPlates,
                            onOpenPlates: { onOpenPlates(set) },
                            onDelete: { onDeleteSet(set) }
                        )
                    }

                    // + Add Set button
                    Button {
                        appState.addSet(entryId: entry.id, type: .normal)
                    } label: {
                        HStack(spacing: 4) {
                            Image(systemName: "plus").font(.caption.weight(.bold))
                            Text("Add set").font(.subheadline.weight(.semibold))
                        }
                        .foregroundColor(palette.primary)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 8)
                        .background(palette.surfaceContainerHigh.opacity(0.6))
                        .clipShape(RoundedRectangle(cornerRadius: 8))
                    }
                    .buttonStyle(.plain)
                    .padding(.top, 2)
                }
                .padding(12)
            }
        }
    }
}

// MARK: - Individual Set Row (with ghost placeholders, RPE strip, timed-set stopwatch, plate button, swipe/menu delete)

private struct WorkoutSetRowView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette

    let workoutId: String
    let entryId: String
    /// 1 for the first row, warm-ups included.
    let position: Int
    let workNumber: Int
    let set: WorkoutSet
    let previous: WorkoutSet?
    let placeholder: WorkoutSet?
    let track: TrackType
    let unit: WeightUnit
    let isPr: Bool
    let canPlates: Bool
    let onOpenPlates: () -> Void
    let onDelete: () -> Void

    @State private var weightText: String
    @State private var repsText: String
    @State private var showRpeStrip: Bool = false
    @FocusState private var focusedField: Field?

    private enum Field { case weight, reps }

    init(
        workoutId: String,
        entryId: String,
        position: Int,
        workNumber: Int,
        set: WorkoutSet,
        previous: WorkoutSet?,
        placeholder: WorkoutSet?,
        track: TrackType,
        unit: WeightUnit,
        isPr: Bool,
        canPlates: Bool,
        onOpenPlates: @escaping () -> Void,
        onDelete: @escaping () -> Void
    ) {
        self.workoutId = workoutId
        self.entryId = entryId
        self.position = position
        self.workNumber = workNumber
        self.set = set
        self.previous = previous
        self.placeholder = placeholder
        self.track = track
        self.unit = unit
        self.isPr = isPr
        self.canPlates = canPlates
        self.onOpenPlates = onOpenPlates
        self.onDelete = onDelete
        self._weightText = State(initialValue: Self.weightText(set, unit: unit))
        self._repsText = State(initialValue: Self.countText(set, track: track))
    }

    private static func weightText(_ set: WorkoutSet, unit: WeightUnit) -> String {
        set.weightKg > 0 ? WeightFormatter.formatKg(set.weightKg, unit: unit) : ""
    }

    private static func countText(_ set: WorkoutSet, track: TrackType) -> String {
        let count = track == .duration ? set.durationSec : set.reps
        return count > 0 ? "\(count)" : ""
    }

    private var weightPlaceholder: String {
        if let pct = set.trainingWeightPercent { return "\(WeightFormatter.format(pct))%" }
        if set.isTrainingWeight && (placeholder?.weightKg ?? 0) <= 0 { return "TW" }
        if let ph = placeholder, ph.weightKg > 0 { return WeightFormatter.formatKg(ph.weightKg, unit: unit) }
        return track == .bodyweightReps ? "BW" : "0"
    }

    private var repsPlaceholder: String {
        if track == .duration {
            return (placeholder?.durationSec ?? 0) > 0 ? "\(placeholder!.durationSec)" : "sec"
        }
        return (placeholder?.reps ?? 0) > 0 ? "\(placeholder!.reps)" : "0"
    }

    var body: some View {
        let timerHere = track == .duration && !set.completed && appState.stopwatch?.setId == set.id
        let timerElsewhere = track == .duration && !set.completed && appState.stopwatch != nil && !timerHere

        VStack(spacing: 4) {
            HStack(spacing: 6) {
                // Set Type badge + menu
                Menu {
                    ForEach(SetType.allCases, id: \.self) { t in
                        Button {
                            var updated = set
                            updated.type = t
                            appState.updateSet(entryId: entryId, updated: updated)
                        } label: {
                            Label(t.label, systemImage: t == set.type ? "checkmark" : "circle")
                        }
                    }
                    if track != .duration {
                        Button {
                            withAnimation { showRpeStrip.toggle() }
                        } label: {
                            Label(showRpeStrip ? "Hide RPE" : "Set RPE", systemImage: "gauge")
                        }
                    }
                    if canPlates {
                        Button(action: onOpenPlates) { Label("Plate calculator", systemImage: "scalemass") }
                    }
                    Divider()
                    Button(role: .destructive, action: onDelete) { Label("Delete set", systemImage: "trash") }
                } label: {
                    Text(set.isTrainingWeight ? "TW" : (set.type == .normal ? "\(workNumber)" : set.type.short))
                        .font(.caption.weight(.bold).monospacedDigit())
                        .foregroundColor(set.isTrainingWeight ? palette.onPrimaryContainer : Fmt.setTypeColor(set.type, palette: palette))
                        .frame(width: 32, height: 34)
                        .background(set.isTrainingWeight ? palette.primaryContainer : Color.clear)
                        .clipShape(RoundedRectangle(cornerRadius: 8))
                }
                .accessibilityLabel("Type of set \(position): \(set.type.label)")

                // Previous column or PR badge (tap to copy previous)
                Button {
                    if let prev = previous, !isPr {
                        focusedField = nil
                        appState.updateSet(entryId: entryId, updated: SetFill.take(set: set, from: prev, track: track))
                    }
                } label: {
                    if isPr {
                        HStack(spacing: 3) {
                            Image(systemName: "trophy.fill").font(.caption2)
                            Text("PR").font(.caption.weight(.bold))
                        }
                        .foregroundColor(palette.tertiary)
                        .frame(maxWidth: .infinity)
                    } else {
                        Text(Fmt.previousText(previous, unit: unit, track: track))
                            .font(.caption.monospacedDigit())
                            .foregroundColor(palette.onSurfaceVariant)
                            .lineLimit(1)
                            .minimumScaleFactor(0.75)
                            .frame(maxWidth: .infinity)
                    }
                }
                .buttonStyle(.plain)

                // Weight field
                if track != .duration {
                    HStack(spacing: 2) {
                        TextField(weightPlaceholder, text: $weightText)
                            .keyboardType(.decimalPad)
                            .multilineTextAlignment(.center)
                            .font(.subheadline.weight(.semibold).monospacedDigit())
                            .foregroundColor(palette.onSurface)
                            .focused($focusedField, equals: .weight)
                            .accessibilityLabel("Weight, set \(position)")
                            .onChange(of: weightText) { raw in
                                // Text that was filled in from the set is rounded, and must not be written back.
                                guard focusedField == .weight else { return }
                                var updated = set
                                updated.weightKg = unit.toKg(Limits.number(raw) ?? 0)
                                appState.updateSet(entryId: entryId, updated: updated)
                            }
                        if canPlates && focusedField == .weight {
                            Button {
                                focusedField = nil
                                onOpenPlates()
                            } label: {
                                Image(systemName: "scalemass.fill")
                                    .font(.caption2)
                                    .foregroundColor(palette.primary)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.horizontal, 4)
                    .frame(width: (canPlates && focusedField == .weight) ? 88 : 72, height: 36)
                    .background(set.isTrainingWeight && !set.completed ? palette.primary.opacity(0.14) : palette.surfaceContainerHighest)
                    .clipShape(RoundedRectangle(cornerRadius: 8))
                }

                // Reps or Duration / Stopwatch field
                if timerHere {
                    let target = appState.stopwatch?.targetSec ?? 0
                    Button {
                        let finalSecs = appState.stopStopwatch()
                        if finalSecs > 0 {
                            var updated = set
                            updated.durationSec = finalSecs
                            appState.updateSet(entryId: entryId, updated: updated)
                            repsText = "\(finalSecs)"
                        }
                    } label: {
                        HStack(spacing: 3) {
                            EverySecond(countingFrom: Date()) { _ in
                                Text("\(appState.currentStopwatchSeconds(for: set.id))")
                                    .font(.subheadline.weight(.bold).monospacedDigit())
                                    .foregroundColor(palette.primary)
                            }
                            if target > 0 {
                                Text("/\(target)")
                                    .font(.caption2.monospacedDigit())
                                    .foregroundColor(palette.primary.opacity(0.65))
                            }
                            Image(systemName: "stop.fill")
                                .font(.caption2)
                                .foregroundColor(palette.primary)
                        }
                        .frame(width: 104, height: 36)
                        .background(palette.primary.opacity(0.16))
                        .clipShape(RoundedRectangle(cornerRadius: 8))
                    }
                    .buttonStyle(.plain)
                } else {
                    HStack(spacing: 2) {
                        TextField(repsPlaceholder, text: $repsText)
                            .keyboardType(.numberPad)
                            .multilineTextAlignment(.center)
                            .font(.subheadline.weight(.semibold).monospacedDigit())
                            .foregroundColor(palette.onSurface)
                            .focused($focusedField, equals: .reps)
                            .accessibilityLabel("\(track == .duration ? "Seconds" : "Reps"), set \(position)")
                            .onChange(of: repsText) { raw in
                                guard focusedField == .reps else { return }
                                let n = Limits.whole(Limits.number(raw) ?? 0, max: Limits.maxSeconds)
                                var updated = set
                                if track == .duration { updated.durationSec = n } else { updated.reps = n }
                                appState.updateSet(entryId: entryId, updated: updated)
                            }
                        if track == .duration && !set.completed && !timerElsewhere {
                            Button {
                                focusedField = nil
                                let target = set.durationSec > 0 ? set.durationSec : (placeholder?.durationSec ?? 0)
                                appState.startStopwatch(workoutId: workoutId, setId: set.id, targetSec: target)
                            } label: {
                                Image(systemName: "play.fill")
                                    .font(.caption2)
                                    .foregroundColor(palette.primary)
                                    .frame(width: 26, height: 36)
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel("Time set \(position)")
                        } else if let rpe = set.rpe, focusedField != .reps {
                            Text("@\(WeightFormatter.format(rpe))")
                                .font(.caption2.weight(.bold))
                                .foregroundColor(palette.primary)
                        }
                    }
                    .padding(.horizontal, 4)
                    .frame(width: track == .duration ? 104 : 64, height: 36)
                    .background(palette.surfaceContainerHighest)
                    .clipShape(RoundedRectangle(cornerRadius: 8))
                }

                // Done checkmark button
                Button {
                    focusedField = nil
                    appState.toggleSetCompleted(entryId: entryId, setId: set.id)
                } label: {
                    Image(systemName: "checkmark")
                        .accessibilityHidden(true) // iOS reads every tick as "selected".
                        .font(.subheadline.weight(.bold))
                        .foregroundColor(set.completed ? palette.onPrimary : palette.onSurfaceVariant.opacity(0.6))
                        .frame(width: 36, height: 36)
                        .background(set.completed ? palette.primary : palette.surfaceContainerHighest)
                        .clipShape(RoundedRectangle(cornerRadius: 8))
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Set \(position) done")
                .accessibilityAddTraits(set.completed ? .isSelected : [])
            }
            .padding(.vertical, 3)
            .padding(.horizontal, 2)

            // RPE strip when editing reps or toggled
            if (focusedField == .reps || showRpeStrip) && track != .duration {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 6) {
                        Text("RPE")
                            .font(.caption.weight(.semibold))
                            .foregroundColor(palette.onSurfaceVariant)
                        ForEach([6.0, 6.5, 7.0, 7.5, 8.0, 8.5, 9.0, 9.5, 10.0], id: \.self) { val in
                            let selected = set.rpe.map { abs($0 - val) < 0.01 } ?? false
                            Button {
                                var updated = set
                                updated.rpe = selected ? nil : val
                                appState.updateSet(entryId: entryId, updated: updated)
                            } label: {
                                Text(WeightFormatter.format(val))
                                    .font(.caption.weight(.semibold).monospacedDigit())
                                    .foregroundColor(selected ? palette.onPrimary : palette.onSurface)
                                    .padding(.horizontal, 9)
                                    .padding(.vertical, 5)
                                    .background(selected ? palette.primary : palette.surfaceContainerHighest)
                                    .clipShape(RoundedRectangle(cornerRadius: 7))
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.leading, 38)
                    .padding(.bottom, 4)
                }
            }
        }
        .background(set.completed ? palette.primary.opacity(0.10) : Color.clear)
        .clipShape(RoundedRectangle(cornerRadius: 10))
        .onChange(of: set) { new in
            if focusedField != .weight { weightText = Self.weightText(new, unit: unit) }
            if focusedField != .reps { repsText = Self.countText(new, track: track) }
        }
        .onChange(of: focusedField) { field in
            if field != .weight { weightText = Self.weightText(set, unit: unit) }
            if field != .reps { repsText = Self.countText(set, track: track) }
        }
        .contextMenu {
            if canPlates { Button(action: onOpenPlates) { Label("Plate calculator", systemImage: "scalemass") } }
            Button(role: .destructive, action: onDelete) { Label("Delete set", systemImage: "trash") }
        }
    }
}
