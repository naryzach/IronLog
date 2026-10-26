import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

public struct ActiveWorkoutView: View {
    @EnvironmentObject var state: AppState
    @State private var showingAddExercisePicker = false
    @State private var showingDiscardAlert = false
    @State private var timerNow = Date()
    let timer = Timer.publish(every: 1, on: .main, in: .common).autoconnect()

    public init() {}

    private var workoutDurationText: String {
        guard let w = state.activeWorkout else { return "00:00" }
        let elapsed = Int64(timerNow.timeIntervalSince1970 - Double(w.startedAt) / 1000.0)
        return WeightFormatter.formatDuration(max(0, elapsed))
    }

    public var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                // Rest timer banner if active
                if let remaining = state.restTimerSecondsRemaining {
                    HStack {
                        Image(systemName: "timer")
                        Text("Rest: \(WeightFormatter.formatDuration(Int64(remaining)))")
                            .fontWeight(.semibold)
                        Spacer()
                        Button("Skip") {
                            state.stopRestTimer()
                        }
                        .font(.caption)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 4)
                        .background(Color.white.opacity(0.3))
                        .cornerRadius(6)
                    }
                    .foregroundColor(.white)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 8)
                    .background(Color.orange)
                }

                ScrollView {
                    VStack(spacing: 16) {
                        // Header Stats Card
                        HStack {
                            VStack(alignment: .leading, spacing: 4) {
                                Text("Duration: \(workoutDurationText)")
                                    .font(.subheadline)
                                    .fontWeight(.semibold)
                                Text("Total Volume: \(state.displayWeight(fromKg: state.activeWorkout?.totalVolumeKg ?? 0)) \(state.weightUnit.label)")
                                    .font(.caption)
                                    .foregroundColor(.secondary)
                            }
                            Spacer()
                        }
                        .padding()
                        .background(Color(UIColor.secondarySystemBackground))
                        .cornerRadius(12)

                        // Exercises in this workout
                        if let w = state.activeWorkout {
                            ForEach(Array(w.exercises.enumerated()), id: \.element.id) { exIdx, we in
                                ActiveExerciseCard(exerciseIndex: exIdx, workoutExercise: we)
                            }
                        }

                        // Add Exercise Button
                        Button {
                            showingAddExercisePicker = true
                        } label: {
                            HStack {
                                Image(systemName: "plus")
                                Text("Add Exercise")
                            }
                            .font(.headline)
                            .frame(maxWidth: .infinity)
                            .padding()
                            .background(Color.blue.opacity(0.15))
                            .foregroundColor(.blue)
                            .cornerRadius(12)
                        }
                    }
                    .padding()
                }
            }
            .navigationTitle(state.activeWorkout?.name ?? "Workout")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Discard") {
                        showingDiscardAlert = true
                    }
                    .foregroundColor(.red)
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Finish") {
                        state.finishActiveWorkout()
                    }
                    .fontWeight(.bold)
                }
            }
            .onReceive(timer) { _ in
                timerNow = Date()
            }
            .sheet(isPresented: $showingAddExercisePicker) {
                ExercisePickerSheet { exId in
                    state.addExerciseToActiveWorkout(exId)
                }
            }
            .alert("Discard Workout?", isPresented: $showingDiscardAlert) {
                Button("Keep Going", role: .cancel) {}
                Button("Discard", role: .destructive) {
                    state.cancelActiveWorkout()
                }
            } message: {
                Text("Are you sure you want to discard this workout? All progress will be lost.")
            }
        }
    }
}

private struct ActiveExerciseCard: View {
    let exerciseIndex: Int
    let workoutExercise: WorkoutExercise
    @EnvironmentObject var state: AppState

    private var exercise: Exercise? {
        state.exercises.first { $0.id == workoutExercise.exerciseId }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text(exercise?.name ?? workoutExercise.exerciseId)
                    .font(.headline)
                Spacer()

                if exercise?.equipment.isBarLoaded ?? false {
                    Button {
                        let lastSetWeight = workoutExercise.sets.last?.weightKg ?? 60.0
                        let displayVal = state.weightUnit.fromKg(lastSetWeight)
                        state.plateCalculatorTarget = displayVal
                        state.showingPlateCalculator = true
                    } label: {
                        Label("Plates", systemImage: "circle.circle")
                            .font(.caption)
                    }
                    .buttonStyle(.bordered)
                }
            }

            // Sets Header
            HStack {
                Text("SET")
                    .frame(width: 36, alignment: .leading)
                Text("WEIGHT (\(state.weightUnit.label))")
                    .frame(maxWidth: .infinity, alignment: .center)
                Text("REPS")
                    .frame(maxWidth: .infinity, alignment: .center)
                Text("DONE")
                    .frame(width: 44, alignment: .trailing)
            }
            .font(.caption2)
            .foregroundColor(.secondary)
            .fontWeight(.bold)

            // Sets List
            ForEach(Array(workoutExercise.sets.enumerated()), id: \.element.id) { sIdx, s in
                SetInputRow(exerciseIndex: exerciseIndex, setIndex: sIdx, set: s)
            }

            Button {
                state.addSetToExercise(exerciseIndex: exerciseIndex)
            } label: {
                HStack {
                    Image(systemName: "plus")
                    Text("Add Set")
                }
                .font(.subheadline)
                .foregroundColor(.blue)
            }
            .padding(.top, 4)
        }
        .padding()
        .background(Color(UIColor.secondarySystemBackground))
        .cornerRadius(14)
    }
}

private struct SetInputRow: View {
    let exerciseIndex: Int
    let setIndex: Int
    let set: WorkoutSet
    @EnvironmentObject var state: AppState

    @State private var weightString: String = ""
    @State private var repsString: String = ""

    var body: some View {
        HStack {
            Text("\(setIndex + 1)")
                .font(.subheadline)
                .fontWeight(.bold)
                .frame(width: 36, alignment: .leading)

            TextField("0", text: $weightString)
                .keyboardType(.decimalPad)
                .multilineTextAlignment(.center)
                .textFieldStyle(.roundedBorder)
                .onChange(of: weightString) { newStr in
                    if let val = Double(newStr) {
                        let kg = state.weightUnit.toKg(val)
                        if var w = state.activeWorkout {
                            w.exercises[exerciseIndex].sets[setIndex].weightKg = kg
                            state.activeWorkout = w
                        }
                    }
                }

            TextField("0", text: $repsString)
                .keyboardType(.numberPad)
                .multilineTextAlignment(.center)
                .textFieldStyle(.roundedBorder)
                .onChange(of: repsString) { newStr in
                    if let r = Int(newStr) {
                        if var w = state.activeWorkout {
                            w.exercises[exerciseIndex].sets[setIndex].reps = r
                            state.activeWorkout = w
                        }
                    }
                }

            Button {
                state.toggleSetCompleted(exerciseIndex: exerciseIndex, setIndex: setIndex)
            } label: {
                Image(systemName: set.completed ? "checkmark.circle.fill" : "circle")
                    .font(.title2)
                    .foregroundColor(set.completed ? .green : .secondary)
            }
            .frame(width: 44, alignment: .trailing)
        }
        .onAppear {
            let displayVal = state.weightUnit.fromKg(set.weightKg)
            weightString = WeightFormatter.format(displayVal)
            repsString = "\(set.reps)"
        }
    }
}

public struct ExercisePickerSheet: View {
    @Environment(\.dismiss) var dismiss
    @EnvironmentObject var state: AppState
    let onSelect: (String) -> Void
    @State private var searchText = ""

    public var body: some View {
        NavigationStack {
            List {
                ForEach(filteredExercises) { ex in
                    HStack {
                        Image(systemName: ex.equipment.sfSymbol)
                            .foregroundColor(.blue)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(ex.name)
                                .font(.body)
                            Text(ex.primaryMuscles.map { $0.label }.joined(separator: ", "))
                                .font(.caption)
                                .foregroundColor(.secondary)
                        }
                        Spacer()
                    }
                    .contentShape(Rectangle())
                    .onTapGesture {
                        onSelect(ex.id)
                        dismiss()
                    }
                }
            }
            .searchable(text: $searchText, prompt: "Search exercises...")
            .navigationTitle("Select Exercise")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
            }
        }
    }

    private var filteredExercises: [Exercise] {
        if searchText.trimmingCharacters(in: .whitespaces).isEmpty {
            return state.exercises
        }
        return state.exercises.filter {
            $0.name.localizedCaseInsensitiveContains(searchText) ||
            $0.primaryMuscles.contains { $0.label.localizedCaseInsensitiveContains(searchText) }
        }
    }
}
