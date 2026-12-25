import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

public struct HistoryView: View {
    @EnvironmentObject var state: AppState

    public init() {}

    private var completedWorkouts: [Workout] {
        state.workouts.filter { $0.finishedAt != nil }.sorted { $0.startedAt > $1.startedAt }
    }

    public var body: some View {
        NavigationStack {
            Group {
                if completedWorkouts.isEmpty {
                    emptyStateView
                } else {
                    List {
                        ForEach(completedWorkouts) { w in
                            WorkoutHistoryCard(workout: w)
                                .swipeActions(edge: .trailing, allowsFullSwipe: true) {
                                    Button(role: .destructive) {
                                        state.repository.deleteWorkout(id: w.id)
                                        state.refresh()
                                    } label: {
                                        Label("Delete", systemImage: "trash")
                                    }
                                }
                        }
                    }
                    .listStyle(.insetGrouped)
                }
            }
            .navigationTitle("History")
        }
    }

    private var emptyStateView: some View {
        VStack(spacing: 12) {
            Image(systemName: "calendar.badge.clock")
                .font(.system(size: 48))
                .foregroundColor(.secondary)
            Text("No Workouts Recorded")
                .font(.headline)
            Text("Complete a workout from the Workout tab to start building your workout history.")
                .font(.subheadline)
                .foregroundColor(.secondary)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 32)
        }
    }
}

private struct WorkoutHistoryCard: View {
    let workout: Workout
    @EnvironmentObject var state: AppState

    private var dateString: String {
        let f = DateFormatter()
        f.dateStyle = .medium
        f.timeStyle = .short
        return f.string(from: Date(timeIntervalSince1970: Double(workout.startedAt) / 1000.0))
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(workout.name)
                        .font(.headline)
                    Text(dateString)
                        .font(.caption)
                        .foregroundColor(.secondary)
                }
                Spacer()
                Text(WeightFormatter.formatDuration(workout.durationSeconds))
                    .font(.subheadline)
                    .fontWeight(.semibold)
                    .foregroundColor(.blue)
            }

            HStack(spacing: 16) {
                HStack(spacing: 4) {
                    Image(systemName: "scalemass.fill")
                        .font(.caption2)
                    Text("\(state.displayWeight(fromKg: workout.totalVolumeKg)) \(state.weightUnit.label)")
                }
                HStack(spacing: 4) {
                    Image(systemName: "dumbbell.fill")
                        .font(.caption2)
                    Text("\(workout.exercises.count) exercises")
                }
                HStack(spacing: 4) {
                    Image(systemName: "checkmark.circle.fill")
                        .font(.caption2)
                    let totalSets = workout.exercises.reduce(0) { $0 + $1.sets.filter { $0.completed }.count }
                    Text("\(totalSets) sets")
                }
            }
            .font(.caption)
            .foregroundColor(.secondary)

            // Exercise items preview
            let exMap = Dictionary(uniqueKeysWithValues: state.exercises.map { ($0.id, $0.name) })
            VStack(alignment: .leading, spacing: 4) {
                ForEach(workout.exercises) { we in
                    let name = exMap[we.exerciseId] ?? we.exerciseId
                    let completedSets = we.sets.filter { $0.completed }
                    if !completedSets.isEmpty {
                        HStack {
                            Text("• \(completedSets.count) × \(name)")
                                .font(.caption)
                            Spacer()
                            if let topSet = completedSets.max(by: { $0.weightKg < $1.weightKg }) {
                                Text("top: \(state.displayWeight(fromKg: topSet.weightKg)) \(state.weightUnit.label)")
                                    .font(.caption2)
                                    .foregroundColor(.secondary)
                            }
                        }
                    }
                }
            }
            .padding(.top, 4)
        }
        .padding(.vertical, 4)
    }
}
