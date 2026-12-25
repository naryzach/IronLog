import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

public struct ExercisesView: View {
    @EnvironmentObject var state: AppState
    @State private var selectedGroup: MuscleGroup? = nil
    @State private var searchText = ""
    @State private var showingCreateExercise = false
    @State private var selectedExercise: Exercise? = nil

    public init() {}

    private var filteredExercises: [Exercise] {
        var list = state.exercises
        if let group = selectedGroup {
            list = list.filter { $0.primaryMuscles.contains { $0.group == group } }
        }
        if !searchText.trimmingCharacters(in: .whitespaces).isEmpty {
            let q = searchText.lowercased()
            list = list.filter {
                $0.name.lowercased().contains(q) ||
                $0.equipment.label.lowercased().contains(q) ||
                $0.primaryMuscles.contains { $0.label.lowercased().contains(q) }
            }
        }
        return list.sorted { (a, b) in
            if a.isFavorite != b.isFavorite { return a.isFavorite && !b.isFavorite }
            return a.name < b.name
        }
    }

    public var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                // Muscle group chips bar
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        MuscleChip(title: "All", isSelected: selectedGroup == nil) {
                            selectedGroup = nil
                        }
                        ForEach(MuscleGroup.allCases, id: \.self) { g in
                            MuscleChip(title: g.label, isSelected: selectedGroup == g) {
                                selectedGroup = g
                            }
                        }
                    }
                    .padding(.horizontal)
                    .padding(.vertical, 8)
                }
                .background(Color(UIColor.secondarySystemBackground))

                // Exercise List
                List {
                    ForEach(filteredExercises) { ex in
                        ExerciseRow(exercise: ex)
                            .contentShape(Rectangle())
                            .onTapGesture {
                                selectedExercise = ex
                            }
                    }
                }
                .listStyle(.plain)
                .searchable(text: $searchText, prompt: "Search exercises, equipment, muscles...")
            }
            .navigationTitle("Exercises")
            .toolbar {
                ToolbarItem(placement: .primaryAction) {
                    Button {
                        showingCreateExercise = true
                    } label: {
                        Image(systemName: "plus")
                    }
                }
            }
            .sheet(item: $selectedExercise) { ex in
                ExerciseDetailSheet(exercise: ex)
            }
            .sheet(isPresented: $showingCreateExercise) {
                CreateExerciseSheet()
            }
        }
    }
}

private struct MuscleChip: View {
    let title: String
    let isSelected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.subheadline)
                .fontWeight(isSelected ? .semibold : .regular)
                .padding(.horizontal, 14)
                .padding(.vertical, 6)
                .background(isSelected ? Color.blue : Color(UIColor.tertiarySystemBackground))
                .foregroundColor(isSelected ? .white : .primary)
                .cornerRadius(16)
        }
    }
}

private struct ExerciseRow: View {
    let exercise: Exercise
    @EnvironmentObject var state: AppState

    var body: some View {
        HStack(spacing: 14) {
            Image(systemName: exercise.equipment.sfSymbol)
                .font(.title2)
                .foregroundColor(.blue)
                .frame(width: 32)

            VStack(alignment: .leading, spacing: 3) {
                Text(exercise.name)
                    .font(.body)
                    .fontWeight(.medium)

                HStack(spacing: 6) {
                    Text(exercise.equipment.label)
                    Text("·")
                    Text(exercise.primaryMuscles.map { $0.label }.joined(separator: ", "))
                }
                .font(.caption)
                .foregroundColor(.secondary)
            }

            Spacer()

            Button {
                state.repository.toggleFavorite(exerciseId: exercise.id)
                state.refresh()
            } label: {
                Image(systemName: exercise.isFavorite ? "star.fill" : "star")
                    .foregroundColor(exercise.isFavorite ? .yellow : .secondary)
            }
            .buttonStyle(.plain)
        }
        .padding(.vertical, 4)
    }
}

public struct ExerciseDetailSheet: View {
    @Environment(\.dismiss) var dismiss
    @EnvironmentObject var state: AppState
    let exercise: Exercise

    private var pr: ExercisePR? {
        WorkoutAnalytics.personalRecords(for: exercise.id, workouts: state.workouts, formula: state.repository.defaultFormula)
    }

    public var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    // Header Card
                    VStack(alignment: .leading, spacing: 8) {
                        HStack {
                            Image(systemName: exercise.equipment.sfSymbol)
                                .font(.title)
                                .foregroundColor(.blue)
                            Text(exercise.name)
                                .font(.title2)
                                .fontWeight(.bold)
                            Spacer()
                        }

                        HStack(spacing: 8) {
                            Text(exercise.equipment.label)
                                .font(.caption)
                                .padding(.horizontal, 8)
                                .padding(.vertical, 4)
                                .background(Color(UIColor.tertiarySystemBackground))
                                .cornerRadius(6)

                            Text(exercise.trackType.label)
                                .font(.caption)
                                .padding(.horizontal, 8)
                                .padding(.vertical, 4)
                                .background(Color(UIColor.tertiarySystemBackground))
                                .cornerRadius(6)
                        }
                    }
                    .padding()
                    .background(Color(UIColor.secondarySystemBackground))
                    .cornerRadius(14)

                    // PR Highlight Card if available
                    if let pr = pr {
                        VStack(alignment: .leading, spacing: 8) {
                            HStack {
                                Image(systemName: "trophy.fill")
                                    .foregroundColor(.yellow)
                                Text("PERSONAL BEST")
                                    .font(.caption)
                                    .fontWeight(.bold)
                                    .foregroundColor(.secondary)
                            }
                            HStack(spacing: 24) {
                                VStack(alignment: .leading) {
                                    Text("Estimated 1RM")
                                        .font(.caption2)
                                        .foregroundColor(.secondary)
                                    Text("\(state.displayWeight(fromKg: pr.max1RmKg)) \(state.weightUnit.label)")
                                        .font(.headline)
                                        .fontWeight(.bold)
                                }
                                VStack(alignment: .leading) {
                                    Text("Max Weight Lifted")
                                        .font(.caption2)
                                        .foregroundColor(.secondary)
                                    Text("\(state.displayWeight(fromKg: pr.maxWeightKg)) \(state.weightUnit.label)")
                                        .font(.headline)
                                        .fontWeight(.bold)
                                }
                            }
                        }
                        .padding()
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(Color(UIColor.secondarySystemBackground))
                        .cornerRadius(14)
                    }

                    // Muscles Card
                    VStack(alignment: .leading, spacing: 8) {
                        Text("Target Muscles")
                            .font(.headline)
                        Text("Primary: " + exercise.primaryMuscles.map { $0.label }.joined(separator: ", "))
                            .font(.subheadline)
                        if !exercise.secondaryMuscles.isEmpty {
                            Text("Secondary: " + exercise.secondaryMuscles.map { $0.label }.joined(separator: ", "))
                                .font(.subheadline)
                                .foregroundColor(.secondary)
                        }
                    }
                    .padding()
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(Color(UIColor.secondarySystemBackground))
                    .cornerRadius(14)

                    // Instructions
                    if !exercise.instructions.isEmpty {
                        VStack(alignment: .leading, spacing: 8) {
                            Text("Instructions")
                                .font(.headline)
                            Text(exercise.instructions)
                                .font(.subheadline)
                        }
                        .padding()
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(Color(UIColor.secondarySystemBackground))
                        .cornerRadius(14)
                    }

                    // Tips
                    if !exercise.tips.isEmpty {
                        VStack(alignment: .leading, spacing: 8) {
                            Text("Form Tips")
                                .font(.headline)
                            Text(exercise.tips)
                                .font(.subheadline)
                                .foregroundColor(.secondary)
                        }
                        .padding()
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(Color(UIColor.secondarySystemBackground))
                        .cornerRadius(14)
                    }
                }
                .padding()
            }
            .navigationTitle("Exercise Details")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
        }
    }
}

public struct CreateExerciseSheet: View {
    @Environment(\.dismiss) var dismiss
    @EnvironmentObject var state: AppState

    @State private var name: String = ""
    @State private var equipment: Equipment = .barbell
    @State private var trackType: TrackType = .weightReps
    @State private var selectedMuscle: Muscle = .chest
    @State private var instructions: String = ""

    public var body: some View {
        NavigationStack {
            Form {
                Section(header: Text("Exercise Info")) {
                    TextField("Exercise Name", text: $name)
                    Picker("Equipment", selection: $equipment) {
                        ForEach(Equipment.allCases, id: \.self) { eq in
                            Text(eq.label).tag(eq)
                        }
                    }
                    Picker("Track Type", selection: $trackType) {
                        ForEach(TrackType.allCases, id: \.self) { tt in
                            Text(tt.label).tag(tt)
                        }
                    }
                    Picker("Primary Muscle", selection: $selectedMuscle) {
                        ForEach(Muscle.allCases, id: \.self) { m in
                            Text(m.label).tag(m)
                        }
                    }
                }

                Section(header: Text("Instructions (Optional)")) {
                    TextField("Step-by-step guidance", text: $instructions, axis: .vertical)
                        .lineLimit(3...5)
                }
            }
            .navigationTitle("New Exercise")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        let newEx = Exercise(
                            name: name,
                            equipment: equipment,
                            trackType: trackType,
                            primaryMuscles: [selectedMuscle],
                            instructions: instructions
                        )
                        state.repository.addExercise(newEx)
                        state.refresh()
                        dismiss()
                    }
                    .disabled(name.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }
        }
    }
}
