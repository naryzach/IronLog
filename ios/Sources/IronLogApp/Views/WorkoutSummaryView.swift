import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

/// Read-only finished workout summary matching Android's `WorkoutSummaryView`,
/// with Edit mode, Repeat workout, Change date/time, Save as routine, and Delete workout.
public struct WorkoutSummaryView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette
    @Environment(\.dismiss) private var dismiss

    let workoutId: String

    @State private var editingMode: Bool = false
    @State private var showingDateSheet: Bool = false
    @State private var showingSaveRoutine: Bool = false
    @State private var routineName: String = ""
    @State private var showingDeleteConfirm: Bool = false
    @State private var startDateEdit: Date = Date()
    @State private var durationMinutesEdit: Int = 60
    @State private var workoutNameEdit: String = ""
    @State private var workoutNotesEdit: String = ""

    public init(workoutId: String) {
        self.workoutId = workoutId
    }

    private var workout: Workout? {
        appState.workouts.first { $0.id == workoutId }
    }

    public var body: some View {
        Group {
            if let workout = workout {
                if editingMode {
                    editFinishedWorkoutView(workout)
                } else {
                    summaryReadOnlyView(workout)
                }
            } else {
                EmptyStateView(systemImage: "doc.questionmark", title: "Workout not found", message: "This workout may have been deleted.")
            }
        }
        .background(palette.background.ignoresSafeArea())
        .navigationTitle(workout?.name ?? "Workout")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if let w = workout {
                ToolbarItem(placement: .primaryAction) {
                    Menu {
                        Button {
                            workoutNameEdit = w.name
                            workoutNotesEdit = w.notes
                            editingMode.toggle()
                        } label: {
                            Label(editingMode ? "View summary" : "Edit workout", systemImage: "pencil")
                        }
                        Button {
                            startDateEdit = Date(timeIntervalSince1970: Double(w.startedAt) / 1000.0)
                            durationMinutesEdit = max(1, Int(w.durationSeconds / 60))
                            showingDateSheet = true
                        } label: {
                            Label("Change date & time", systemImage: "calendar.badge.clock")
                        }
                        Button {
                            routineName = w.name
                            showingSaveRoutine = true
                        } label: {
                            Label("Save as routine", systemImage: "bookmark")
                        }
                        Button {
                            appState.repeatWorkout(w)
                        } label: {
                            Label("Repeat workout", systemImage: "arrow.counterclockwise")
                        }
                        Divider()
                        Button(role: .destructive) {
                            showingDeleteConfirm = true
                        } label: {
                            Label("Delete workout", systemImage: "trash")
                        }
                    } label: {
                        Image(systemName: "ellipsis.circle")
                    }
                }
            }
        }
        .sheet(isPresented: $showingDateSheet) {
            NavigationStack {
                Form {
                    DatePicker("Started at", selection: $startDateEdit)
                    Stepper("Duration: \(durationMinutesEdit) min", value: $durationMinutesEdit, in: 1...600, step: 5)
                }
                .navigationTitle("Date & time")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) { Button("Cancel") { showingDateSheet = false } }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Save") {
                            if var w = workout {
                                let startMs = Int64(startDateEdit.timeIntervalSince1970 * 1000)
                                w.startedAt = startMs
                                w.finishedAt = startMs + Int64(durationMinutesEdit) * 60_000
                                appState.repository.saveWorkout(w)
                                appState.refresh()
                            }
                            showingDateSheet = false
                        }
                    }
                }
            }
        }
        .alert("Save as routine", isPresented: $showingSaveRoutine) {
            TextField("Routine name", text: $routineName)
            Button("Save") {
                if let w = workout {
                    _ = appState.saveWorkoutAsRoutine(w, name: routineName.trimmingCharacters(in: .whitespacesAndNewlines))
                }
            }
            Button("Cancel", role: .cancel) {}
        }
        .alert("Delete workout?", isPresented: $showingDeleteConfirm) {
            Button("Delete", role: .destructive) {
                appState.repository.deleteWorkout(id: workoutId)
                appState.refresh()
                dismiss()
            }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("This workout will be permanently deleted.")
        }
    }

    private func summaryReadOnlyView(_ w: Workout) -> some View {
        let exMap = appState.exercisesById
        let allPrs = Analytics.personalRecordEvents(records: appState.allSetRecords, formula: appState.settings.oneRmFormula)
        let workoutPrs = Dictionary(
            allPrs.filter { $0.workoutId == w.id }.map { ($0.exerciseId, $0) },
            uniquingKeysWith: { first, _ in first }
        )
        let summary = WorkoutSummary.of(workout: w, exercises: exMap, records: workoutPrs, formula: appState.settings.oneRmFormula)
        let marks = SupersetMarks.of(summary.exercises.map(\.entry.supersetId))
        let unit = appState.weightUnit

        return ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(Fmt.fullDate(w.startedAt))
                        .font(.headline.weight(.semibold))
                        .foregroundColor(palette.onSurface)
                    let timeLine = w.finishedAt != nil
                        ? "\(Fmt.time(w.startedAt)) – \(Fmt.time(w.finishedAt!))"
                        : Fmt.time(w.startedAt)
                    Text(timeLine)
                        .font(.subheadline)
                        .foregroundColor(palette.onSurfaceVariant)
                }
                .padding(.horizontal, 4)

                // 6 stat tiles (2 rows of 3)
                VStack(spacing: 8) {
                    HStack(spacing: 8) {
                        StatTile("Duration", value: WeightFormatter.formatDurationShort(summary.durationMs))
                        StatTile("Volume", value: WeightFormatter.formatVolume(summary.volumeKg, unit: unit))
                        StatTile("Sets", value: "\(summary.sets)", sub: summary.warmupSets > 0 ? "\(summary.warmupSets) warm-up" : nil)
                    }
                    HStack(spacing: 8) {
                        StatTile("Exercises", value: "\(summary.exercises.count)")
                        StatTile("Reps", value: "\(summary.reps)")
                        StatTile("Records", value: "\(summary.records)")
                    }
                }

                // Muscles worked + MuscleMap
                if !summary.muscleLoad.isEmpty {
                    musclesWorkedCard(summary.muscleLoad)
                }

                // Notes
                if !w.notes.isEmpty {
                    AppCard {
                        VStack(alignment: .leading, spacing: 4) {
                            Text("Notes")
                                .font(.caption.weight(.semibold))
                                .foregroundColor(palette.onSurfaceVariant)
                            Text(w.notes)
                                .font(.subheadline)
                                .foregroundColor(palette.onSurface)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(14)
                    }
                }

                // Exercise Summary Cards
                ForEach(Array(summary.exercises.enumerated()), id: \.element.id) { idx, exSum in
                    exerciseSummaryCard(exSum, unit: unit, mark: marks[idx])
                }

                // Bottom action buttons
                HStack(spacing: 10) {
                    Button {
                        workoutNameEdit = w.name
                        workoutNotesEdit = w.notes
                        editingMode = true
                    } label: {
                        Label("Edit workout", systemImage: "pencil")
                            .font(.subheadline.weight(.semibold))
                            .frame(maxWidth: .infinity)
                            .frame(height: 44)
                            .foregroundColor(palette.primary)
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(palette.outlineVariant, lineWidth: 1))
                    }
                    .buttonStyle(.plain)

                    Button {
                        appState.repeatWorkout(w)
                    } label: {
                        Label("Repeat", systemImage: "arrow.counterclockwise")
                            .font(.subheadline.weight(.semibold))
                            .frame(maxWidth: .infinity)
                            .frame(height: 44)
                            .foregroundColor(palette.onSecondaryContainer)
                            .background(palette.secondaryContainer)
                            .clipShape(RoundedRectangle(cornerRadius: 12))
                    }
                    .buttonStyle(.plain)
                }
                .padding(.top, 4)
            }
            .padding(.horizontal, 12)
            .padding(.top, 8)
            .padding(.bottom, 40)
        }
    }

    private func musclesWorkedCard(_ load: [Muscle: Double]) -> some View {
        let top = load.sorted { $0.value > $1.value }.prefix(6)
        let peak = top.first?.value ?? 1.0
        var heat: [Muscle: Double] = [:]
        for m in Muscle.allCases {
            if let v = load[m] {
                heat[m] = 0.3 + 0.7 * (v / max(0.01, peak))
            } else {
                heat[m] = 0.0
            }
        }

        return AppCard {
            HStack(alignment: .center, spacing: 12) {
                MuscleMapView(heat: heat, showLabels: false)
                    .frame(maxWidth: 155)
                VStack(alignment: .leading, spacing: 6) {
                    Text("Muscles worked")
                        .font(.caption.weight(.semibold))
                        .foregroundColor(palette.onSurfaceVariant)
                    ForEach(Array(top), id: \.key) { m, sets in
                        HStack {
                            Text(m.label)
                                .font(.subheadline)
                                .foregroundColor(palette.onSurface)
                            Spacer()
                            Text("\(WeightFormatter.format(sets)) \(sets == 1.0 ? "set" : "sets")")
                                .font(.subheadline.monospacedDigit())
                                .foregroundColor(palette.onSurfaceVariant)
                        }
                    }
                }
            }
            .padding(14)
        }
    }

    private func exerciseSummaryCard(_ ex: ExerciseSummary, unit: WeightUnit, mark: SupersetMark?) -> some View {
        let track = ex.exercise?.trackType ?? .weightReps
        let accent = mark.map { SupersetColors.color(slot: $0.slot, palette: palette) }
        let bg = mark.map { SupersetColors.tintedCardColor(slot: $0.slot, palette: palette) } ?? palette.surfaceContainerLow

        return AppCard(containerColor: bg, cornerRadius: 20) {
            HStack(spacing: 0) {
                if let accent = accent {
                    Rectangle().fill(accent).frame(width: 5)
                }
                VStack(alignment: .leading, spacing: 6) {
                    HStack(alignment: .top) {
                        NavigationLink {
                            if let exercise = ex.exercise {
                                ExerciseStatsView(exercise: exercise)
                            }
                        } label: {
                            VStack(alignment: .leading, spacing: 2) {
                                if let m = mark, let accent = accent {
                                    Text("SUPERSET · \(m.position) of \(m.size)")
                                        .font(.caption2.weight(.bold))
                                        .foregroundColor(accent)
                                }
                                Text(ex.exercise?.displayName ?? "Unknown exercise")
                                    .font(.headline.weight(.bold))
                                    .foregroundColor(palette.primary)
                                let parts: [String] = [
                                    ex.exercise?.equipmentLabel,
                                    (track != .duration ? ex.best.map { "Best \(Fmt.setText($0, track: track, unit: unit))" } : nil),
                                ].compactMap { $0 }
                                if !parts.isEmpty {
                                    Text(parts.joined(separator: " · "))
                                        .font(.caption)
                                        .foregroundColor(palette.onSurfaceVariant)
                                }
                            }
                        }
                        .buttonStyle(.plain)

                        Spacer()

                        if ex.record != nil {
                            HStack(spacing: 3) {
                                Image(systemName: "trophy.fill").font(.caption)
                                Text("PR").font(.caption.weight(.bold))
                            }
                            .foregroundColor(palette.tertiary)
                        }
                    }

                    if !ex.entry.notes.isEmpty {
                        HStack(alignment: .top, spacing: 6) {
                            Image(systemName: "note.text")
                                .font(.caption)
                                .foregroundColor(palette.onSurfaceVariant)
                            Text(ex.entry.notes)
                                .font(.caption)
                                .foregroundColor(palette.onSurface)
                        }
                        .padding(8)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(palette.surfaceContainerHigh)
                        .clipShape(RoundedRectangle(cornerRadius: 8))
                    }

                    if ex.sets.isEmpty {
                        Text("No sets logged")
                            .font(.subheadline)
                            .foregroundColor(palette.onSurfaceVariant)
                    } else {
                        ForEach(Array(ex.sets.enumerated()), id: \.element.id) { idx, s in
                            let workIdx = ex.sets.prefix(idx + 1).filter { $0.type != .warmup }.count
                            HStack(spacing: 8) {
                                Text(s.type == .normal ? "\(workIdx)" : s.type.short)
                                    .font(.subheadline.weight(.bold).monospacedDigit())
                                    .foregroundColor(Fmt.setTypeColor(s.type, palette: palette))
                                    .frame(width: 26)
                                Text(Fmt.setText(s, track: track, unit: unit, withRpe: true))
                                    .font(.body.monospacedDigit())
                                    .foregroundColor(palette.onSurface)
                                Spacer()
                                if s.id == ex.recordSetId {
                                    Image(systemName: "trophy.fill")
                                        .font(.caption)
                                        .foregroundColor(palette.tertiary)
                                }
                            }
                        }
                    }
                }
                .padding(14)
            }
        }
    }

    // MARK: - Edit Past Workout Mode

    private func editFinishedWorkoutView(_ w: Workout) -> some View {
        let exMap = appState.exercisesById
        let unit = appState.weightUnit

        return ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                AppCard {
                    VStack(spacing: 10) {
                        TextField("Workout name", text: $workoutNameEdit)
                            .font(.headline)
                            .padding(10)
                            .background(palette.surfaceContainerHighest)
                            .clipShape(RoundedRectangle(cornerRadius: 8))
                        TextField("Notes", text: $workoutNotesEdit)
                            .font(.subheadline)
                            .padding(10)
                            .background(palette.surfaceContainerHighest)
                            .clipShape(RoundedRectangle(cornerRadius: 8))
                    }
                    .padding(14)
                }

                ForEach(w.orderedExercises) { entry in
                    let ex = exMap[entry.exerciseId]
                    AppCard {
                        VStack(alignment: .leading, spacing: 8) {
                            Text(ex?.displayName ?? "Exercise")
                                .font(.headline.weight(.bold))
                                .foregroundColor(palette.primary)
                            ForEach(entry.orderedSets) { s in
                                HStack {
                                    Text(Fmt.setText(s, track: ex?.trackType ?? .weightReps, unit: unit, withRpe: true))
                                        .font(.subheadline.monospacedDigit())
                                        .foregroundColor(palette.onSurface)
                                    Spacer()
                                    Button(role: .destructive) {
                                        var copy = w
                                        if let ei = copy.exercises.firstIndex(where: { $0.id == entry.id }) {
                                            copy.exercises[ei].sets.removeAll { $0.id == s.id }
                                        }
                                        appState.repository.saveWorkout(copy)
                                        appState.refresh()
                                    } label: {
                                        Image(systemName: "trash").font(.caption)
                                    }
                                }
                            }
                        }
                        .padding(14)
                    }
                }

                Button {
                    var copy = w
                    if !workoutNameEdit.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                        copy.name = workoutNameEdit.trimmingCharacters(in: .whitespacesAndNewlines)
                    }
                    copy.notes = workoutNotesEdit
                    appState.repository.saveWorkout(copy)
                    appState.refresh()
                    editingMode = false
                } label: {
                    Text("Done editing")
                        .font(.headline)
                        .foregroundColor(palette.onPrimary)
                        .frame(maxWidth: .infinity)
                        .frame(height: 46)
                        .background(palette.primary)
                        .clipShape(RoundedRectangle(cornerRadius: 12))
                }
                .buttonStyle(.plain)
            }
            .padding(16)
        }
    }
}
