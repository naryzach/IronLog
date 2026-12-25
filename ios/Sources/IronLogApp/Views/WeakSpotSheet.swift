import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

public struct WeakSpotSheet: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette
    @Environment(\.dismiss) private var dismiss

    let days: Int
    /// Gets the routine when a workout should start with it, and nil when it was only saved.
    let onDone: (Routine?) -> Void

    @State private var routineName: String = "Weak-Spot Focus"

    public init(days: Int = 30, onDone: @escaping (Routine?) -> Void) {
        self.days = days
        self.onDone = onDone
    }

    private var suggestion: WeakSpotSuggestion {
        let settings = appState.settings
        let exMap = appState.exercisesById
        let secWeight = settings.countSecondaryMusclesHalf ? 0.5 : 0.0
        let excludedSec = Set(settings.excludedSecondaryMuscles.compactMap { Muscle.fromAndroidKey($0) })
        let sets = Analytics.muscleSets(
            records: appState.allSetRecords,
            exercises: exMap,
            days: days,
            secondaryWeight: secWeight,
            excludedSecondary: excludedSec
        )
        let target = 10.0 * Double(days) / 7.0
        return WeakSpots.suggest(
            muscleSets: sets,
            exercises: appState.exercises,
            loggedCounts: appState.exerciseUsageCounts(),
            target: target
        )
    }

    private func buildRoutine() -> Routine {
        let items = suggestion.exercises.enumerated().map { idx, pair in
            RoutineExercise(
                exerciseId: pair.exercise.id,
                position: idx,
                targetSetsCount: 3,
                repsMin: 8,
                repsMax: 12,
                restSeconds: appState.settings.defaultRestSeconds
            )
        }
        return Routine(
            name: routineName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? "Weak-Spot Focus" : routineName,
            notes: "Generated to bring up least-worked muscles (last \(days) days).",
            exercises: items
        )
    }

    public var body: some View {
        let s = suggestion
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text("Based on your last \(days) days, these muscles received the fewest hard sets:")
                        .font(.subheadline)
                        .foregroundColor(palette.onSurfaceVariant)

                    LazyVGrid(columns: [GridItem(.adaptive(minimum: 110), spacing: 8)], alignment: .leading, spacing: 8) {
                        ForEach(s.targetMuscles, id: \.muscle) { m, count in
                            Text("\(m.label) (\(WeightFormatter.format(count)))")
                                .font(.caption.weight(.semibold).monospacedDigit())
                                .foregroundColor(palette.onPrimaryContainer)
                                .padding(.horizontal, 10)
                                .padding(.vertical, 6)
                                .background(palette.primaryContainer)
                                .clipShape(Capsule())
                        }
                    }

                    TextField("Routine name", text: $routineName)
                        .padding(10)
                        .background(palette.surfaceContainerHighest)
                        .clipShape(RoundedRectangle(cornerRadius: 8))

                    SectionTitle("Suggested exercises (3 × 8–12)")
                    AppCard {
                        VStack(spacing: 0) {
                            ForEach(Array(s.exercises.enumerated()), id: \.element.exercise.id) { idx, pair in
                                if idx > 0 { Divider().padding(.horizontal, 14) }
                                HStack {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(pair.exercise.displayName)
                                            .font(.subheadline.weight(.semibold))
                                            .foregroundColor(palette.onSurface)
                                        Text("\(pair.muscle.label) · \(pair.exercise.equipmentLabel)")
                                            .font(.caption)
                                            .foregroundColor(palette.onSurfaceVariant)
                                    }
                                    Spacer()
                                    Text("3 × 8–12")
                                        .font(.caption.weight(.semibold).monospacedDigit())
                                        .foregroundColor(palette.primary)
                                }
                                .padding(.horizontal, 14)
                                .padding(.vertical, 10)
                            }
                        }
                    }

                    Button {
                        let r = buildRoutine()
                        appState.repository.saveRoutine(r)
                        appState.refresh()
                        onDone(r)
                    } label: {
                        Text("Save & Start workout")
                            .font(.headline)
                            .foregroundColor(palette.onPrimary)
                            .frame(maxWidth: .infinity)
                            .frame(height: 46)
                            .background(palette.primary)
                            .clipShape(RoundedRectangle(cornerRadius: 12))
                    }
                    .buttonStyle(.plain)
                    .disabled(s.exercises.isEmpty)

                    Button {
                        let r = buildRoutine()
                        appState.repository.saveRoutine(r)
                        appState.refresh()
                        onDone(nil)
                    } label: {
                        Text("Save routine only")
                            .font(.subheadline.weight(.semibold))
                            .foregroundColor(palette.primary)
                            .frame(maxWidth: .infinity)
                            .frame(height: 42)
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(palette.outlineVariant, lineWidth: 1))
                    }
                    .buttonStyle(.plain)
                    .disabled(s.exercises.isEmpty)
                }
                .padding(20)
            }
            .background(palette.background)
            .navigationTitle("Smart weak-spot workout")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
            }
        }
    }
}
