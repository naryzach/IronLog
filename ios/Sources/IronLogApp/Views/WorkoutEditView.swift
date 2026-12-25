import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

/// A form for a workout that is over: one from the history, or one that was done earlier and is only logged now.
/// Everything happens in a draft, so Cancel leaves the history as it was.
struct WorkoutEditView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette
    @Environment(\.dismiss) private var dismiss

    private let isNew: Bool
    private let original: Workout
    @State private var draft: Workout
    @State private var start: Date
    @State private var minutes: Int
    @State private var showingPicker = false
    @State private var showingDiscard = false

    /// Called with the stored workout, before the form closes.
    private let onSaved: (Workout) -> Void

    init(workout: Workout, isNew: Bool, onSaved: @escaping (Workout) -> Void = { _ in }) {
        self.isNew = isNew
        self.onSaved = onSaved
        original = workout
        _draft = State(initialValue: workout)
        _start = State(initialValue: Date(timeIntervalSince1970: Double(workout.startedAt) / 1000))
        _minutes = State(initialValue: min(1440, max(1, Int(workout.durationSeconds / 60))))
    }

    private var result: Workout {
        var copy = draft
        let name = draft.name.trimmingCharacters(in: .whitespacesAndNewlines)
        copy.name = name.isEmpty ? original.name : name
        if start != Date(timeIntervalSince1970: Double(original.startedAt) / 1000) || minutes != Int(original.durationSeconds / 60) {
            copy.startedAt = Int64(start.timeIntervalSince1970 * 1000)
            copy.finishedAt = copy.startedAt + Int64(minutes) * 60_000
        }
        for i in copy.exercises.indices {
            copy.exercises[i].sets.removeAll(where: \.isEmpty)
            for j in copy.exercises[i].sets.indices where !copy.exercises[i].sets[j].completed {
                copy.exercises[i].sets[j].completed = true
                copy.exercises[i].sets[j].completedAt = copy.finishedAt
            }
        }
        copy.exercises.removeAll(where: \.sets.isEmpty)
        return copy.tidied
    }

    private var hasSets: Bool { draft.exercises.contains { $0.sets.contains { !$0.isEmpty } } }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField("Name", text: $draft.name)
                    TextField("Notes", text: $draft.notes, axis: .vertical)
                        .lineLimit(1...5)
                    DatePicker("Started", selection: $start, in: ...Date())
                    Stepper("Duration: \(WeightFormatter.formatDurationShort(Int64(minutes) * 60_000))", value: $minutes, in: 1...1440, step: 5)
                }
                .listRowBackground(palette.surfaceContainerLow)

                ForEach(draft.exercises) { entry in
                    exerciseSection($draft.exercises.element(entry))
                }

                Section {
                    Button {
                        showingPicker = true
                    } label: {
                        Label("Add exercise", systemImage: "plus")
                    }
                } footer: {
                    if !hasSets { Text("Add at least one set to save this workout.") }
                }
                .listRowBackground(palette.surfaceContainerLow)
            }
            .scrollContentBackground(.hidden)
            .background(palette.background.ignoresSafeArea())
            .keyboardDone()
            .navigationTitle(isNew ? "Log a past workout" : "Edit workout")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") {
                        if draft == original { dismiss() } else { showingDiscard = true }
                    }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        let workout = result
                        appState.repository.saveWorkout(workout)
                        appState.refresh()
                        onSaved(workout)
                        dismiss()
                    }
                    .disabled(!hasSets)
                }
            }
            .interactiveDismissDisabled(draft != original)
            .confirmationDialog("Discard your changes?", isPresented: $showingDiscard, titleVisibility: .visible) {
                Button("Discard changes", role: .destructive) { dismiss() }
                Button("Keep editing", role: .cancel) {}
            }
            .sheet(isPresented: $showingPicker) {
                ExercisePickerSheet(multiSelect: true) { ids, asSuperset in
                    add(ids, asSuperset: asSuperset)
                    showingPicker = false
                }
                .environmentObject(appState)
                .environment(\.ironLogPalette, palette)
            }
        }
    }

    private func add(_ ids: [String], asSuperset: Bool) {
        let superset = asSuperset && ids.count > 1 ? RoutineSupersets.newId() : nil
        for id in ids {
            draft.exercises.append(WorkoutExercise(
                exerciseId: id,
                position: draft.exercises.count,
                supersetId: superset,
                sets: [WorkoutSet(position: 0)]
            ))
        }
    }

    private func exerciseSection(_ entry: Binding<WorkoutExercise>) -> some View {
        let exercise = appState.exercisesById[entry.wrappedValue.exerciseId]
        let track = exercise?.trackType ?? .weightReps
        return Section {
            ForEach(Array(entry.wrappedValue.sets.enumerated()), id: \.element.id) { index, set in
                setRow(entry.sets.element(set), number: index + 1, track: track) {
                    entry.wrappedValue.sets.removeAll { $0.id == set.id }
                }
            }
            Button {
                // The next set is usually like the last one.
                var next = WorkoutSet(position: entry.wrappedValue.sets.count)
                if let last = entry.wrappedValue.sets.last { next = SetFill.take(set: next, from: last, track: track) }
                entry.wrappedValue.sets.append(next)
            } label: {
                Label("Add set", systemImage: "plus")
            }
        } header: {
            HStack {
                Text(exercise?.displayName ?? "Unknown exercise")
                    .font(.subheadline.weight(.bold))
                    .foregroundColor(palette.primary)
                    .textCase(nil)
                Spacer()
                Button(role: .destructive) {
                    draft.exercises.removeAll { $0.id == entry.wrappedValue.id }
                } label: {
                    Image(systemName: "trash")
                }
                .accessibilityLabel("Remove \(exercise?.displayName ?? "exercise")")
            }
        }
        .listRowBackground(palette.surfaceContainerLow)
    }

    private func setRow(_ set: Binding<WorkoutSet>, number: Int, track: TrackType, onDelete: @escaping () -> Void) -> some View {
        let unit = appState.weightUnit
        let value = set.wrappedValue
        return HStack(spacing: 8) {
            Menu {
                Picker("Type", selection: set.type) {
                    ForEach(SetType.allCases, id: \.self) { Text($0.label).tag($0) }
                }
            } label: {
                Text(value.type == .normal ? "\(number)" : value.type.short)
                    .font(.subheadline.weight(.bold).monospacedDigit())
                    .foregroundColor(Fmt.setTypeColor(value.type, palette: palette))
                    .frame(width: 28, height: 34)
            }
            .accessibilityLabel("Type of set \(number): \(value.type.label)")

            if track != .duration {
                NumberField(
                    track == .bodyweightReps ? "BW" : "0",
                    label: "Weight, set \(number)",
                    value: value.weightKg > 0 ? unit.fromKg(value.weightKg) : nil
                ) { set.wrappedValue.weightKg = Limits.weightKg(unit.toKg($0 ?? 0)) }
                Text(track == .bodyweightReps ? "+\(unit.label) ×" : "\(unit.label) ×")
                    .font(.caption)
                    .foregroundColor(palette.onSurfaceVariant)
            }
            if track == .duration {
                NumberField("0", label: "Seconds, set \(number)", value: value.durationSec > 0 ? Double(value.durationSec) : nil, decimal: false) {
                    set.wrappedValue.durationSec = Limits.whole($0 ?? 0, max: Limits.maxSeconds)
                }
            } else {
                NumberField("0", label: "Reps, set \(number)", value: value.reps > 0 ? Double(value.reps) : nil, decimal: false) {
                    set.wrappedValue.reps = Limits.whole($0 ?? 0, max: Limits.maxReps)
                }
            }
            Text(track == .duration ? "sec" : "reps")
                .font(.caption)
                .foregroundColor(palette.onSurfaceVariant)

            Button(role: .destructive, action: onDelete) {
                Image(systemName: "minus.circle")
            }
            .buttonStyle(.borderless)
            .accessibilityLabel("Delete set \(number)")
        }
    }
}
