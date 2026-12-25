import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

public struct HomeWorkoutsView: View {
    @EnvironmentObject var state: AppState
    @State private var editingRoutine: Routine? = nil
    @State private var showingCreateRoutine = false

    public init() {}

    public var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 20) {
                    // Quick Start Card
                    quickStartCard

                    // Routines Section
                    routinesSection
                }
                .padding()
            }
            .navigationTitle("IronLog")
            .sheet(isPresented: $showingCreateRoutine) {
                RoutineEditSheet(routine: nil)
            }
            .sheet(item: $editingRoutine) { r in
                RoutineEditSheet(routine: r)
            }
        }
    }

    private var quickStartCard: some View {
        VStack(alignment: .leading, spacing: 14) {
            Text("Quick Start")
                .font(.headline)

            Button {
                state.startWorkout()
            } label: {
                HStack {
                    Image(systemName: "plus.circle.fill")
                        .font(.title2)
                    Text("Start Empty Workout")
                        .fontWeight(.semibold)
                    Spacer()
                    Image(systemName: "chevron.right")
                }
                .foregroundColor(.white)
                .padding()
                .background(Color.blue)
                .cornerRadius(12)
            }
        }
        .padding()
        .background(Color(UIColor.secondarySystemBackground))
        .cornerRadius(16)
    }

    private var routinesSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text("Routines")
                    .font(.headline)
                Spacer()
                Button {
                    showingCreateRoutine = true
                } label: {
                    Label("New Routine", systemImage: "plus")
                        .font(.subheadline)
                }
            }

            if state.routines.isEmpty {
                Text("No routines yet. Create one or start an empty workout.")
                    .font(.subheadline)
                    .foregroundColor(.secondary)
                    .padding(.vertical, 8)
            } else {
                ForEach(state.routines) { r in
                    RoutineCard(routine: r, onStart: {
                        state.startWorkout(from: r)
                    }, onEdit: {
                        editingRoutine = r
                    })
                }
            }
        }
    }
}

private struct RoutineCard: View {
    let routine: Routine
    let onStart: () -> Void
    let onEdit: () -> Void
    @EnvironmentObject var state: AppState

    private var exerciseNames: String {
        let exMap = Dictionary(uniqueKeysWithValues: state.exercises.map { ($0.id, $0.name) })
        let names = routine.exercises.compactMap { exMap[$0.exerciseId] }
        return names.joined(separator: ", ")
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(routine.name)
                        .font(.headline)
                    if !routine.notes.isEmpty {
                        Text(routine.notes)
                            .font(.caption)
                            .foregroundColor(.secondary)
                    }
                }
                Spacer()

                Button(action: onStart) {
                    Text("Start")
                        .font(.subheadline)
                        .fontWeight(.bold)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 6)
                        .background(Color.blue)
                        .foregroundColor(.white)
                        .cornerRadius(8)
                }
            }

            if !exerciseNames.isEmpty {
                Text(exerciseNames)
                    .font(.caption)
                    .foregroundColor(.secondary)
                    .lineLimit(2)
            }

            HStack {
                Text("\(routine.exercises.count) exercises")
                    .font(.caption2)
                    .foregroundColor(.secondary)
                Spacer()
                Button("Edit", action: onEdit)
                    .font(.caption)
                    .foregroundColor(.blue)
            }
        }
        .padding()
        .background(Color(UIColor.secondarySystemBackground))
        .cornerRadius(12)
    }
}
