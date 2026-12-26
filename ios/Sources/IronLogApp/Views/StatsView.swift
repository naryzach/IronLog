import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

public struct StatsView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette

    @State private var selectedDays: Int = 30
    @State private var showAllMuscles: Bool = false
    @State private var showingWeakSpot: Bool = false
    @State private var selectedExercise: Exercise? = nil
    @State private var selectedWorkoutId: String? = nil

    public init() {}

    public var body: some View {
        let records = appState.allSetRecords
        let settings = appState.settings
        let exMap = appState.exercisesById
        let overview = Analytics.overview(
            records: records,
            firstWeekday: settings.weekStart.firstWeekday,
            formula: settings.oneRmFormula
        )

        NavigationStack {
            Group {
                if overview.totalWorkouts == 0 {
                    EmptyStateView(
                        systemImage: "chart.xyaxis.line",
                        title: "Nothing to chart yet",
                        message: "Finish a workout and your progress, volume and muscle balance show up here."
                    )
                } else {
                    statsScrollContent(overview: overview, records: records, settings: settings, exMap: exMap)
                }
            }
            .background(palette.background.ignoresSafeArea())
            .navigationTitle("Stats")
            .compatNavigationDestination(item: $selectedExercise) { ex in
                ExerciseStatsView(exercise: ex)
            }
            .compatNavigationDestination(item: $selectedWorkoutId) { wid in
                WorkoutSummaryView(workoutId: wid)
            }
            .sheet(isPresented: $showingWeakSpot, onDismiss: { appState.sheetClosed() }) {
                WeakSpotSheet(days: selectedDays == 0 ? 7 : selectedDays) { toStart in
                    if let toStart { appState.whenSheetCloses { appState.startWorkout(from: toStart) } }
                    showingWeakSpot = false
                }
                .environmentObject(appState)
                .environment(\.ironLogPalette, palette)
            }
        }
    }

    private func statsScrollContent(
        overview: Overview,
        records: [SetRecord],
        settings: AppSettings,
        exMap: [String: Exercise]
    ) -> some View {
        let useLandmarks = settings.volumeLandmarksEnabled
        let activeDays = (!useLandmarks && selectedDays == 0) ? 30 : selectedDays
        let secWeight = settings.countSecondaryMusclesHalf ? 0.5 : 0.0
        let excludedSec = Set(settings.excludedSecondaryMuscles.compactMap { Muscle.fromAndroidKey($0) })

        let muscleSets: [Muscle: Double] = activeDays == 0
            ? Analytics.currentWeekMuscleSets(
                records: records, exercises: exMap,
                firstWeekday: settings.weekStart.firstWeekday,
                secondaryWeight: secWeight, excludedSecondary: excludedSec
            )
            : Analytics.muscleSets(
                records: records, exercises: exMap, days: activeDays,
                secondaryWeight: secWeight, excludedSecondary: excludedSec
            )

        let weeksInPeriod = activeDays <= 7 ? 1.0 : Double(activeDays) / 7.0
        var weeklyMuscleSets: [Muscle: Double] = [:]
        for m in Muscle.allCases { weeklyMuscleSets[m] = (muscleSets[m] ?? 0.0) / weeksInPeriod }

        let effectiveDays = activeDays == 0 ? 7 : activeDays
        let classicTarget = 10.0 * Double(effectiveDays) / 7.0

        var heat: [Muscle: Double] = [:]
        for m in Muscle.allCases {
            if useLandmarks {
                let lm = VolumeLandmarks.of(m)
                heat[m] = min(1.0, max(0.0, (weeklyMuscleSets[m] ?? 0.0) / Double(lm.mavHigh)))
            } else {
                heat[m] = min(1.0, max(0.0, (muscleSets[m] ?? 0.0) / classicTarget))
            }
        }

        let sortedMuscles = VolumeLandmarks.sortMuscles(
            muscleSets: useLandmarks ? weeklyMuscleSets : muscleSets,
            order: settings.volumeSortOrder,
            useLandmarks: useLandmarks,
            classicTarget: classicTarget
        )

        let usageCounts = appState.exerciseUsageCounts()
        let topExercises: [(Exercise, Int)] = usageCounts
            .sorted { $0.value > $1.value }
            .prefix(8)
            .compactMap { id, n in exMap[id].map { ($0, n) } }

        return ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                // 4 Overview Stat Tiles
                HStack(spacing: 8) {
                    StatTile("Workouts", value: "\(overview.totalWorkouts)", sub: "\(overview.workoutsLast30Days) in 30 days")
                    StatTile("Streak", value: "\(overview.currentStreakWeeks) wk", sub: "best \(overview.longestStreakWeeks) wk")
                }
                HStack(spacing: 8) {
                    StatTile("Total volume", value: WeightFormatter.formatVolume(overview.totalVolumeKg, unit: settings.unit))
                    StatTile("Total sets", value: "\(overview.totalSets)")
                }

                // 12-week Workouts Bar Chart
                SectionTitle("Workouts per week")
                AppCard(cornerRadius: 20) {
                    IronBarChart(
                        points: overview.weeks.enumerated().map { idx, b in
                            ChartPoint(id: idx, label: Fmt.shortDay(b.weekStart), value: Double(b.workouts))
                        },
                        barColor: palette.primary,
                        labelEvery: 3
                    )
                    .padding(14)
                }

                // 12-week Weekly Volume Bar Chart
                SectionTitle("Weekly volume (\(settings.unit.label))")
                AppCard(cornerRadius: 20) {
                    IronBarChart(
                        points: overview.weeks.enumerated().map { idx, b in
                            ChartPoint(id: idx, label: Fmt.shortDay(b.weekStart), value: settings.unit.fromKg(b.volumeKg))
                        },
                        barColor: palette.secondary,
                        labelEvery: 3
                    )
                    .padding(14)
                }

                // Muscle Balance & Volume Landmarks
                HStack {
                    SectionTitle(useLandmarks ? "Muscle balance & weekly volume" : "Muscle balance")
                    Spacer()
                    Button {
                        appState.updateSettings { $0.volumeLandmarksEnabled.toggle() }
                    } label: {
                        Text(useLandmarks ? "MEV/MAV/MRV" : "Classic")
                            .font(.caption.weight(.semibold))
                            .foregroundColor(palette.primary)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 5)
                            .background(palette.primaryContainer.opacity(0.6))
                            .clipShape(Capsule())
                    }
                    .buttonStyle(.plain)
                }

                // Window & Secondary toggles
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        if useLandmarks {
                            windowChip("This week (\(settings.weekStart.shortLabel))", days: 0, active: activeDays)
                        }
                        windowChip("7 days", days: 7, active: activeDays)
                        windowChip("30 days", days: 30, active: activeDays)
                        windowChip("90 days", days: 90, active: activeDays)
                    }
                }

                if useLandmarks {
                    HStack(spacing: 8) {
                        filterPill("Direct + 0.5× sec", selected: settings.countSecondaryMusclesHalf) {
                            appState.updateSettings { $0.countSecondaryMusclesHalf = true }
                        }
                        filterPill("Direct only", selected: !settings.countSecondaryMusclesHalf) {
                            appState.updateSettings { $0.countSecondaryMusclesHalf = false }
                        }
                        Spacer()
                        Menu {
                            ForEach(VolumeSortOrder.allCases, id: \.self) { order in
                                Button {
                                    appState.updateSettings { $0.volumeSortOrder = order }
                                } label: {
                                    Label(order.label, systemImage: settings.volumeSortOrder == order ? "checkmark" : "arrow.up.arrow.down")
                                }
                            }
                        } label: {
                            HStack(spacing: 4) {
                                Text("Sort: \(settings.volumeSortOrder.label)")
                                    .font(.caption.weight(.semibold))
                                Image(systemName: "chevron.down").font(.caption2)
                            }
                            .foregroundColor(palette.onSurfaceVariant)
                        }
                    }
                }

                // MuscleMap Heat Card
                AppCard(cornerRadius: 20) {
                    VStack(spacing: 10) {
                        MuscleMapView(heat: heat)
                            .frame(maxWidth: 260)

                        HStack(spacing: 6) {
                            Text(useLandmarks ? "Below MEV" : "Less")
                                .font(.caption2)
                                .foregroundColor(palette.onSurfaceVariant)
                            LinearGradient(
                                colors: [palette.muscleIdle, palette.muscleWarm, palette.muscleHot],
                                startPoint: .leading,
                                endPoint: .trailing
                            )
                            .frame(height: 8)
                            .clipShape(RoundedRectangle(cornerRadius: 4))
                            Text(useLandmarks ? "MAV+" : "More")
                                .font(.caption2)
                                .foregroundColor(palette.onSurfaceVariant)
                        }

                        Text(useLandmarks
                             ? "Primary = 1 set, \(settings.countSecondaryMusclesHalf ? "0.5× secondary" : "direct only") (warm-ups excluded)."
                             : "Color compares your hard sets (warm-ups excluded) with about 10 per muscle per week.")
                            .font(.caption)
                            .foregroundColor(palette.onSurfaceVariant)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }
                    .padding(14)
                }

                // Muscle Volume Ranking
                AppCard {
                    VStack(spacing: 8) {
                        let visible = showAllMuscles ? sortedMuscles : Array(sortedMuscles.prefix(6))
                        ForEach(visible, id: \.muscle) { row in
                            muscleRow(row.muscle, sets: row.sets, useLandmarks: useLandmarks, classicTarget: classicTarget, isWeeklyAvg: activeDays > 7)
                        }

                        HStack {
                            Button(showAllMuscles ? "Show less" : "Show all \(Muscle.allCases.count) muscles") {
                                withAnimation { showAllMuscles.toggle() }
                            }
                            .font(.caption.weight(.semibold))
                            .foregroundColor(palette.primary)

                            Spacer()

                            Button {
                                showingWeakSpot = true
                            } label: {
                                Label("Build weak-spot workout", systemImage: "sparkles")
                                    .font(.caption.weight(.semibold))
                                    .foregroundColor(palette.primary)
                            }
                        }
                        .padding(.top, 4)
                    }
                    .padding(14)
                }

                // Recent PRs
                if !overview.recentPrs.isEmpty {
                    SectionTitle("Recent PRs (30 days)")
                    AppCard {
                        VStack(spacing: 0) {
                            ForEach(Array(overview.recentPrs.prefix(8).enumerated()), id: \.element.id) { idx, pr in
                                if idx > 0 { Divider().padding(.horizontal, 14) }
                                Button {
                                    if !pr.workoutId.isEmpty { selectedWorkoutId = pr.workoutId }
                                } label: {
                                    HStack(spacing: 10) {
                                        Image(systemName: "trophy.fill")
                                            .font(.subheadline)
                                            .foregroundColor(palette.tertiary)
                                        VStack(alignment: .leading, spacing: 2) {
                                            Text(exMap[pr.exerciseId]?.displayName ?? pr.exerciseId)
                                                .font(.subheadline.weight(.semibold))
                                                .foregroundColor(palette.onSurface)
                                                .lineLimit(1)
                                            Text("\(WeightFormatter.formatKg(pr.weightKg, unit: settings.unit)) \(settings.unit.label) × \(pr.reps)")
                                                .font(.caption.monospacedDigit())
                                                .foregroundColor(palette.onSurfaceVariant)
                                        }
                                        Spacer()
                                        Text(Fmt.shortDay(pr.date))
                                            .font(.caption)
                                            .foregroundColor(palette.onSurfaceVariant)
                                    }
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 10)
                                    .contentShape(Rectangle())
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                }

                // Top Exercises (tap for per-exercise stats)
                if !topExercises.isEmpty {
                    SectionTitle("Exercises")
                    AppCard {
                        VStack(spacing: 0) {
                            ForEach(Array(topExercises.enumerated()), id: \.element.0.id) { idx, pair in
                                if idx > 0 { Divider().padding(.horizontal, 14) }
                                Button {
                                    selectedExercise = pair.0
                                } label: {
                                    HStack {
                                        VStack(alignment: .leading, spacing: 2) {
                                            Text(pair.0.displayName)
                                                .font(.subheadline.weight(.semibold))
                                                .foregroundColor(palette.onSurface)
                                                .lineLimit(1)
                                            Text("\(pair.0.equipmentLabel) · \(WeightFormatter.count(pair.1, "set"))")
                                                .font(.caption)
                                                .foregroundColor(palette.onSurfaceVariant)
                                        }
                                        Spacer()
                                        Image(systemName: "chevron.right")
                                            .font(.caption)
                                            .foregroundColor(palette.onSurfaceVariant)
                                    }
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 10)
                                    .contentShape(Rectangle())
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 4)
            .padding(.bottom, 120)
        }
    }

    private func muscleRow(_ muscle: Muscle, sets: Double, useLandmarks: Bool, classicTarget: Double, isWeeklyAvg: Bool) -> some View {
        let lm = VolumeLandmarks.of(muscle)
        let zone = VolumeLandmarks.zoneFor(weeklySets: sets, landmark: lm)
        let maxScale = useLandmarks ? Double(lm.mrv) : classicTarget
        let fillFrac = min(1.0, max(0.0, sets / max(1.0, maxScale)))
        let suffix = (useLandmarks && isWeeklyAvg) ? "/wk" : ""

        return VStack(alignment: .leading, spacing: 4) {
            HStack {
                Text(muscle.label)
                    .font(.subheadline.weight(.medium))
                    .foregroundColor(palette.onSurface)
                Spacer()
                if useLandmarks {
                    Text(zone.label)
                        .font(.caption2.weight(.bold))
                        .foregroundColor(zoneColor(zone))
                        .padding(.horizontal, 6)
                        .padding(.vertical, 2)
                        .background(zoneColor(zone).opacity(0.14))
                        .clipShape(Capsule())
                }
                Text("\(WeightFormatter.format(sets))\(suffix)")
                    .font(.subheadline.weight(.semibold).monospacedDigit())
                    .foregroundColor(palette.onSurface)
                    .frame(minWidth: 46, alignment: .trailing)
            }

            GeometryReader { geo in
                ZStack(alignment: .leading) {
                    Capsule().fill(palette.surfaceContainerHighest)
                    Capsule()
                        .fill(useLandmarks ? zoneColor(zone) : palette.primary)
                        .frame(width: max(sets > 0 ? 4 : 0, geo.size.width * CGFloat(fillFrac)))
                }
            }
            .frame(height: 7)

            if useLandmarks {
                Text("MEV \(lm.mev) · MAV \(lm.mavLow)–\(lm.mavHigh) · MRV \(lm.mrv)")
                    .font(.caption2.monospacedDigit())
                    .foregroundColor(palette.onSurfaceVariant)
            }
        }
    }

    private func zoneColor(_ zone: VolumeZone) -> Color {
        switch zone {
        case .belowMev: return palette.outline
        case .mevToMav: return palette.secondary
        case .mavOptimal: return palette.success
        case .highMav: return palette.tertiary
        case .overMrv: return palette.error
        }
    }

    private func windowChip(_ title: String, days: Int, active: Int) -> some View {
        filterPill(title, selected: active == days) {
            selectedDays = days
        }
    }

    private func filterPill(_ title: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(.caption.weight(.semibold))
                .foregroundColor(selected ? palette.onPrimaryContainer : palette.onSurfaceVariant)
                .padding(.horizontal, 12)
                .padding(.vertical, 6)
                .background(selected ? palette.primaryContainer : palette.surfaceContainer)
                .clipShape(Capsule())
                .overlay(Capsule().stroke(selected ? palette.primary : palette.outlineVariant, lineWidth: 1))
        }
        .buttonStyle(.plain)
    }
}
