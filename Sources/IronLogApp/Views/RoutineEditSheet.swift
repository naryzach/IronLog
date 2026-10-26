import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

public struct RoutineEditSheet: View {
    @Environment(\.dismiss) var dismiss
    @EnvironmentObject var state: AppState

    let routine: Routine?

    @State private var name: String = ""
    @State private var notes: String = ""
    @State private var exercises: [RoutineExercise] = []
    @State private var showingAddExercisePicker = false

    public init(routine: Routine? = nil) {
        self.routine = routine
    }

    public var body: some View {
        NavigationStack {
            Form {
                Section(header: Text("Routine Information")) {
                    TextField("Routine Name (e.g. Upper Body)", text: $name)
                    TextField("Notes (e.g. 3-4 days a week)", text: $notes)
                }

                Section(header: Text("Exercises")) {
                    let exMap = Dictionary(uniqueKeysWithValues: state.exercises.map { ($0.id, $0.name) })
                    ForEach(Array(exercises.enumerated()), id: \.element.id) { idx, re in
                        HStack {
                            Text("\(idx + 1).")
                                .foregroundColor(.secondary)
                            Text(exMap[re.exerciseId] ?? re.exerciseId)
                                .fontWeight(.medium)
                            Spacer()
                            Text("\(re.targetSets.count) sets")
                                .font(.caption)
                                .foregroundColor(.secondary)
                        }
                    }
                    .onDelete { indices in
                        exercises.remove(atOffsets: indices)
                    }

                    Button {
                        showingAddExercisePicker = true
                    } label: {
                        Label("Add Exercise", systemImage: "plus")
                    }
                }
            }
            .navigationTitle(routine != nil ? "Edit Routine" : "New Routine")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        saveRoutine()
                        dismiss()
                    }
                    .disabled(name.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }
            .onAppear {
                if let r = routine {
                    name = r.name
                    notes = r.notes
                    exercises = r.exercises
                }
            }
            .sheet(isPresented: $showingAddExercisePicker) {
                ExercisePickerSheet { exId in
                    let newRe = RoutineExercise(
                        exerciseId: exId,
                        position: exercises.count,
                        targetSets: [
                            RoutineSet(position: 0, targetReps: 10),
                            RoutineSet(position: 1, targetReps: 10),
                            RoutineSet(position: 2, targetReps: 10)
                        ]
                    )
                    exercises.append(newRe)
                }
            }
        }
    }

    private func saveRoutine() {
        if let existing = routine {
            let updated = Routine(id: existing.id, name: name, notes: notes, exercises: exercises)
            state.repository.saveRoutine(updated)
        } else {
            let newR = Routine(name: name, notes: notes, exercises: exercises)
            state.repository.saveRoutine(newR)
        }
        state.refresh()
    }
}
