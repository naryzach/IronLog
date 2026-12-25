import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

/// Finished workouts grouped by sticky month headers, with compact vs full card toggle,
/// `+` Log past workout, and Android-parity Superset history marks (4pt colored left gutter bar in full mode;
/// colored bold ` + ` join in compact mode).
public struct HistoryView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette
    @State private var selectedWorkoutId: String? = nil
    @State private var pastDraft: Workout? = nil

    public init() {}

    private var groupedByMonth: [(month: String, workouts: [Workout])] {
        let finished = appState.finishedWorkouts
        var order: [String] = []
        var buckets: [String: [Workout]] = [:]
        for w in finished {
            let m = Fmt.month(w.startedAt)
            if buckets[m] == nil { order.append(m) }
            buckets[m, default: []].append(w)
        }
        return order.map { ($0, buckets[$0] ?? []) }
    }

    public var body: some View {
        let compact = appState.settings.historyCompact
        let exMap = appState.exercisesById

        NavigationStack {
            Group {
                if appState.finishedWorkouts.isEmpty {
                    EmptyStateView(
                        systemImage: "clock.arrow.circlepath",
                        title: "No workouts yet",
                        message: "Finished workouts show up here. Tap + to log one you did earlier."
                    )
                } else {
                    ScrollView {
                        LazyVStack(alignment: .leading, spacing: 10, pinnedViews: [.sectionHeaders]) {
                            ForEach(groupedByMonth, id: \.month) { section in
                                Section {
                                    ForEach(section.workouts) { w in
                                        Button {
                                            selectedWorkoutId = w.id
                                        } label: {
                                            HistoryWorkoutCard(
                                                workout: w,
                                                exercises: exMap,
                                                unit: appState.weightUnit,
                                                compact: compact
                                            )
                                        }
                                        .buttonStyle(.plain)
                                    }
                                } header: {
                                    Text(section.month)
                                        .font(.subheadline.weight(.bold))
                                        .foregroundColor(palette.primary)
                                        .frame(maxWidth: .infinity, alignment: .leading)
                                        .padding(.vertical, 8)
                                        .background(palette.background)
                                }
                            }
                        }
                        .padding(.horizontal, 16)
                        .padding(.bottom, 120)
                    }
                }
            }
            .background(palette.background.ignoresSafeArea())
            .navigationTitle("History")
            .toolbar {
                ToolbarItemGroup(placement: .primaryAction) {
                    Button {
                        appState.updateSettings { $0.historyCompact.toggle() }
                    } label: {
                        Image(systemName: compact ? "rectangle.grid.1x2" : "list.bullet")
                            .accessibilityLabel(compact ? "Show full summaries" : "Show compact cards")
                    }
                    Button {
                        pastDraft = appState.draftOfPastWorkout()
                    } label: {
                        Image(systemName: "plus")
                            .accessibilityLabel("Log a past workout")
                    }
                }
            }
            .sheet(item: $pastDraft) { draft in
                WorkoutEditView(workout: draft, isNew: true)
                    .environmentObject(appState)
                    .environment(\.ironLogPalette, palette)
            }
            .compatNavigationDestination(item: $selectedWorkoutId) { wid in
                WorkoutSummaryView(workoutId: wid)
            }
        }
    }
}

private struct HistoryWorkoutCard: View {
    @Environment(\.ironLogPalette) private var palette
    let workout: Workout
    let exercises: [String: Exercise]
    let unit: WeightUnit
    let compact: Bool

    var body: some View {
        let entries = workout.orderedExercises
        let marks = SupersetMarks.ofExercises(entries)
        let hasSupersets = marks.contains { $0 != nil }

        AppCard(cornerRadius: 20) {
            VStack(alignment: .leading, spacing: 4) {
                HStack(alignment: .firstTextBaseline) {
                    Text(workout.name)
                        .font(.headline.weight(.bold))
                        .foregroundColor(palette.onSurface)
                        .lineLimit(1)
                    Spacer(minLength: 8)
                    Text(Fmt.relativeDay(workout.startedAt))
                        .font(.caption.weight(.medium))
                        .foregroundColor(palette.onSurfaceVariant)
                }

                Text("\(WeightFormatter.formatDurationShort(workout.durationMs)) · \(WeightFormatter.count(workout.completedSetsCount, "set")) · \(WeightFormatter.formatVolume(workout.totalVolumeKg, unit: unit))")
                    .font(.subheadline.monospacedDigit())
                    .foregroundColor(palette.onSurfaceVariant)

                if compact {
                    compactExerciseSummary(entries: entries, marks: marks)
                } else if !entries.isEmpty {
                    Divider()
                        .padding(.vertical, 6)

                    // Full mode: zero spacing between rows so adjacent superset bars join seamlessly!
                    VStack(spacing: 0) {
                        ForEach(Array(entries.enumerated()), id: \.element.id) { idx, e in
                            let ex = exercises[e.exerciseId]
                            let mark = marks[idx]
                            let accent = mark.map { SupersetColors.color(slot: $0.slot, palette: palette) }
                            let doneCount = e.sets.filter(\.completed).count

                            HStack(spacing: 0) {
                                if hasSupersets {
                                    RoundedRectangle(cornerRadius: 2)
                                        .fill(accent ?? Color.clear)
                                        .frame(width: 4)
                                        .padding(.top, mark?.position == 1 ? 2 : 0)
                                        .padding(.bottom, (mark != nil && mark?.position == mark?.size) ? 2 : 0)
                                    Spacer().frame(width: 8)
                                }

                                HStack(spacing: 4) {
                                    if let accent = accent {
                                        Image(systemName: "link")
                                            .font(.caption2.weight(.bold))
                                            .foregroundColor(accent)
                                    }
                                    HStack(spacing: 6) {
                                        Text(ex?.displayName ?? "Unknown exercise")
                                            .font(.subheadline)
                                            .foregroundColor(palette.onSurface)
                                            .lineLimit(1)
                                        if let eq = ex?.equipmentLabel {
                                            Text(eq)
                                                .font(.caption)
                                                .foregroundColor(palette.onSurfaceVariant)
                                                .lineLimit(1)
                                        }
                                    }
                                    Spacer(minLength: 8)
                                    Text(WeightFormatter.count(doneCount, "set"))
                                        .font(.subheadline.weight(.semibold).monospacedDigit())
                                        .foregroundColor(palette.onSurface)
                                }
                                .padding(.vertical, 4)
                            }
                        }
                    }
                }
            }
            .padding(16)
        }
    }

    @ViewBuilder
    private func compactExerciseSummary(entries: [WorkoutExercise], marks: [SupersetMark?]) -> some View {
        let groups: [[Int]] = {
            var out: [[Int]] = []
            for i in entries.indices {
                if (marks[i]?.position ?? 1) > 1, !out.isEmpty {
                    out[out.count - 1].append(i)
                } else {
                    out.append([i])
                }
            }
            return out
        }()

        let namedGroups: [[(Int, String)]] = groups.map { g in
            g.compactMap { i in
                exercises[entries[i].exerciseId].map { (i, $0.displayName) }
            }
        }.filter { !$0.isEmpty }

        if !namedGroups.isEmpty {
            let text: Text = {
                var result = Text("")
                for (gi, group) in namedGroups.prefix(4).enumerated() {
                    if gi > 0 { result = result + Text(" · ").foregroundColor(palette.onSurfaceVariant) }
                    for (k, pair) in group.enumerated() {
                        if k > 0 {
                            let slot = marks[pair.0]?.slot ?? 0
                            result = result + Text(" + ")
                                .fontWeight(.bold)
                                .foregroundColor(SupersetColors.color(slot: slot, palette: palette))
                        }
                        result = result + Text(pair.1).foregroundColor(palette.onSurfaceVariant)
                    }
                }
                if namedGroups.count > 4 {
                    result = result + Text(" +\(namedGroups.count - 4)").foregroundColor(palette.onSurfaceVariant)
                }
                return result
            }()

            text
                .font(.caption)
                .lineLimit(2)
                .padding(.top, 2)
        }
    }
}

