import SwiftUI
#if canImport(IronLogKit)
import IronLogKit
#endif

public struct ExerciseStatsView: View {
    @EnvironmentObject private var appState: AppState
    @Environment(\.ironLogPalette) private var palette

    let exercise: Exercise

    private enum Metric: String, CaseIterable, Identifiable {
        case e1rm = "Est. 1RM"
        case top = "Top"
        case volume = "Volume"
        case reps = "Reps"
        case time = "Time"
        var id: String { rawValue }
    }

    @State private var timeframe: Timeframe = Timeframe(preset: .all)
    @State private var metric: Metric = .e1rm
    @State private var showingCustomDates: Bool = false
    @State private var customStart: Date = Calendar.current.date(byAdding: .month, value: -3, to: Date()) ?? Date()
    @State private var customEnd: Date = Date()
    @State private var selectedWorkoutId: String? = nil

    public init(exercise: Exercise) {
        self.exercise = exercise
    }

    public var body: some View {
        let records = appState.allSetRecords
        let settings = appState.settings
        let unit = settings.unit
        let formula = settings.oneRmFormula
        let timed = exercise.trackType == .duration
        let bodyweight = exercise.trackType == .bodyweightReps
        let metrics: [Metric] = timed ? [.time] : [.e1rm, .top, .volume, .reps]
        let activeMetric = timed ? .time : (metric == .time ? .e1rm : metric)

        let ever = Analytics.exerciseStats(records: records, exerciseId: exercise.id, formula: formula)
        let filteredRecords = records.filter {
            $0.exerciseId == exercise.id && timeframe.contains(Analytics.toDate($0.date))
        }
        let stats = Analytics.exerciseStats(records: filteredRecords, exerciseId: exercise.id, formula: formula)

        let chartPoints: [ChartPoint] = stats.sessions.enumerated().compactMap { idx, s in
            guard let val = metricValue(s, metric: activeMetric, unit: unit) else { return nil }
            let rounded = (val * 10.0).rounded() / 10.0
            return ChartPoint(
                id: idx,
                label: Fmt.shortDayYear(s.date),
                value: rounded,
                detail: metricDetail(s, metric: activeMetric, unit: unit),
                date: s.date
            )
        }
        let suffix: String = activeMetric == .reps ? "" : (activeMetric == .time ? "s" : " \(unit.label)")

        Group {
            if ever.sessions.isEmpty {
                EmptyStateView(
                    systemImage: "chart.xyaxis.line",
                    title: "No history yet",
                    message: "Log this exercise in a workout and your progress shows up here."
                )
            } else {
                ScrollView {
                    VStack(alignment: .leading, spacing: 12) {
                        // Timeframe chip bar
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 8) {
                                ForEach(TimeframePreset.allCases, id: \.self) { preset in
                                    let selected = timeframe.preset == preset
                                    Button {
                                        if preset == .custom {
                                            showingCustomDates = true
                                        } else {
                                            timeframe = Timeframe(preset: preset)
                                        }
                                    } label: {
                                        Text(preset.shortLabel)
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
                        }

                        if stats.sessions.isEmpty {
                            EmptyStateView(
                                systemImage: "calendar.badge.exclamationmark",
                                title: "Nothing in this range",
                                message: "Pick a longer timeframe, or All time, to see your sessions."
                            )
                        } else {
                            // Summary tiles
                            if timed {
                                HStack(spacing: 8) {
                                    StatTile("Longest hold", value: "\(stats.longestHoldSeconds)s", sub: stats.longestHoldDate.map(Fmt.shortDayYear)) {
                                        if let wid = stats.longestHoldWorkoutId { selectedWorkoutId = wid }
                                    }
                                    StatTile("Sessions", value: "\(stats.sessions.count)", sub: "\(stats.totalSets) sets")
                                }
                            } else {
                                HStack(spacing: 8) {
                                    StatTile(
                                        "Heaviest",
                                        value: stats.heaviestKg > 0 ? "\(WeightFormatter.formatKg(stats.heaviestKg, unit: unit)) \(unit.label)" : "-",
                                        sub: stats.heaviestReps > 0 ? "\(stats.heaviestReps) reps" : nil
                                    ) {
                                        if let wid = stats.heaviestWorkoutId { selectedWorkoutId = wid }
                                    }
                                    StatTile(
                                        "Est. 1RM",
                                        value: stats.bestE1rmKg.map { WeightFormatter.formatRoundedKg($0, unit: unit) } ?? "-",
                                        sub: stats.bestE1rmReps > 0 ? "\(WeightFormatter.formatKg(stats.bestE1rmWeightKg, unit: unit)) × \(stats.bestE1rmReps)" : nil
                                    ) {
                                        if let wid = stats.bestE1rmWorkoutId { selectedWorkoutId = wid }
                                    }
                                }
                                HStack(spacing: 8) {
                                    StatTile(
                                        "Best session volume",
                                        value: stats.bestSessionVolumeKg > 0 ? WeightFormatter.formatVolume(stats.bestSessionVolumeKg, unit: unit) : "-",
                                        sub: stats.bestVolumeDate.map(Fmt.shortDayYear)
                                    ) {
                                        if let wid = stats.bestVolumeWorkoutId { selectedWorkoutId = wid }
                                    }
                                    StatTile("Sessions", value: "\(stats.sessions.count)", sub: "\(stats.totalSets) sets")
                                }
                            }

                            // Progress Chart
                            SectionTitle("Progress")
                            if metrics.count > 1 {
                                Picker("Metric", selection: $metric) {
                                    ForEach(metrics) { m in
                                        Text(m.rawValue).tag(m)
                                    }
                                }
                                .pickerStyle(.segmented)
                            }

                            AppCard(cornerRadius: 20) {
                                IronLineChart(points: chartPoints, unit: suffix)
                                    .padding(12)
                            }

                            if activeMetric == .e1rm {
                                Text("Estimated with the \(formula.label) formula from sets of 15 reps or fewer.")
                                    .font(.caption)
                                    .foregroundColor(palette.onSurfaceVariant)
                            }

                            // Rep Records / Weight-Rep Records
                            let showByWeight = !timed && (activeMetric == .reps || (stats.repRecords.isEmpty && !stats.weightRepRecords.isEmpty))
                            if showByWeight && !stats.weightRepRecords.isEmpty {
                                SectionTitle("Weight-rep records")
                                AppCard {
                                    VStack(spacing: 8) {
                                        HStack {
                                            Text("Weight").frame(maxWidth: .infinity, alignment: .leading)
                                            Text("Best reps").frame(maxWidth: .infinity, alignment: .center)
                                            Text("When").frame(maxWidth: .infinity, alignment: .trailing)
                                        }
                                        .font(.caption.weight(.semibold))
                                        .foregroundColor(palette.onSurfaceVariant)
                                        Divider()
                                        ForEach(stats.weightRepRecords.sorted { $0.reps > $1.reps }.prefix(15)) { r in
                                            Button {
                                                if !r.workoutId.isEmpty { selectedWorkoutId = r.workoutId }
                                            } label: {
                                                HStack {
                                                    let wText = r.weightKg <= 0 ? "BW" : (bodyweight ? "+\(WeightFormatter.formatKg(r.weightKg, unit: unit)) \(unit.label)" : "\(WeightFormatter.formatKg(r.weightKg, unit: unit)) \(unit.label)")
                                                    Text(wText)
                                                        .font(.subheadline.weight(.semibold).monospacedDigit())
                                                        .foregroundColor(palette.onSurface)
                                                        .frame(maxWidth: .infinity, alignment: .leading)
                                                    Text("\(r.reps) reps")
                                                        .font(.subheadline.monospacedDigit())
                                                        .foregroundColor(palette.onSurface)
                                                        .frame(maxWidth: .infinity, alignment: .center)
                                                    Text(Fmt.shortDayYear(r.date))
                                                        .font(.caption)
                                                        .foregroundColor(palette.onSurfaceVariant)
                                                        .frame(maxWidth: .infinity, alignment: .trailing)
                                                }
                                            }
                                            .buttonStyle(.plain)
                                        }
                                    }
                                    .padding(14)
                                }
                            } else if !stats.repRecords.isEmpty {
                                SectionTitle("Rep records")
                                AppCard {
                                    VStack(spacing: 8) {
                                        HStack {
                                            Text("Reps").frame(width: 44, alignment: .leading)
                                            Text(activeMetric == .e1rm ? "Best est. 1RM" : (activeMetric == .volume ? "Best volume" : "Best weight"))
                                                .frame(maxWidth: .infinity, alignment: .leading)
                                            Text("When").frame(alignment: .trailing)
                                        }
                                        .font(.caption.weight(.semibold))
                                        .foregroundColor(palette.onSurfaceVariant)
                                        Divider()
                                        ForEach(stats.repRecords.sorted { $0.weightKg > $1.weightKg }.prefix(15)) { r in
                                            Button {
                                                if !r.workoutId.isEmpty { selectedWorkoutId = r.workoutId }
                                            } label: {
                                                HStack {
                                                    Text("\(r.reps)")
                                                        .font(.subheadline.weight(.semibold).monospacedDigit())
                                                        .foregroundColor(palette.onSurface)
                                                        .frame(width: 44, alignment: .leading)
                                                    Text(repRecordText(r, metric: activeMetric, unit: unit))
                                                        .font(.subheadline.monospacedDigit())
                                                        .foregroundColor(palette.onSurface)
                                                        .frame(maxWidth: .infinity, alignment: .leading)
                                                    Text(Fmt.shortDayYear(r.date))
                                                        .font(.caption)
                                                        .foregroundColor(palette.onSurfaceVariant)
                                                }
                                            }
                                            .buttonStyle(.plain)
                                        }
                                    }
                                    .padding(14)
                                }
                            }

                            // Recent Sessions
                            SectionTitle("Sessions")
                            AppCard {
                                VStack(spacing: 0) {
                                    ForEach(Array(stats.sessions.reversed().prefix(20).enumerated()), id: \.element.id) { idx, s in
                                        if idx > 0 { Divider().padding(.horizontal, 14) }
                                        Button {
                                            selectedWorkoutId = s.workoutId
                                        } label: {
                                            HStack {
                                                VStack(alignment: .leading, spacing: 2) {
                                                    Text(Fmt.shortDayYear(s.date))
                                                        .font(.subheadline.weight(.semibold))
                                                        .foregroundColor(palette.onSurface)
                                                    Text(timed
                                                         ? "\(WeightFormatter.count(s.sets, "set")) · \(s.totalSeconds)s total"
                                                         : "\(WeightFormatter.count(s.sets, "set")) · Top \(WeightFormatter.formatKg(s.topWeightKg, unit: unit)) \(unit.label) × \(s.topWeightReps)")
                                                        .font(.caption.monospacedDigit())
                                                        .foregroundColor(palette.onSurfaceVariant)
                                                }
                                                Spacer()
                                                if let e1 = s.bestE1rmKg, !timed {
                                                    Text("1RM \(WeightFormatter.formatRoundedKg(e1, unit: unit))")
                                                        .font(.caption.weight(.semibold).monospacedDigit())
                                                        .foregroundColor(palette.primary)
                                                }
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
                    .padding(.top, 8)
                    .padding(.bottom, 120)
                }
            }
        }
        .background(palette.background.ignoresSafeArea())
        .navigationTitle(exercise.displayName)
        .navigationBarTitleDisplayMode(.inline)
        .compatNavigationDestination(item: $selectedWorkoutId) { wid in
            WorkoutSummaryView(workoutId: wid)
        }
        .sheet(isPresented: $showingCustomDates) {
            NavigationStack {
                Form {
                    DatePicker("From", selection: $customStart, displayedComponents: .date)
                    DatePicker("To", selection: $customEnd, displayedComponents: .date)
                }
                .navigationTitle("Custom timeframe")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) { Button("Cancel") { showingCustomDates = false } }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Apply") {
                            timeframe = Timeframe(preset: .custom, customStart: customStart, customEnd: customEnd)
                            showingCustomDates = false
                        }
                    }
                }
            }
        }
    }

    private func metricValue(_ s: SessionPoint, metric: Metric, unit: WeightUnit) -> Double? {
        switch metric {
        case .e1rm: return s.bestE1rmKg.map { unit.fromKg($0) }
        case .top: let v = unit.fromKg(s.topWeightKg); return v > 0 ? v : nil
        case .volume: let v = unit.fromKg(s.volumeKg); return v > 0 ? v : nil
        case .reps: return s.totalReps > 0 ? Double(s.totalReps) : nil
        case .time: return s.totalSeconds > 0 ? Double(s.totalSeconds) : nil
        }
    }

    private func metricDetail(_ s: SessionPoint, metric: Metric, unit: WeightUnit) -> String? {
        switch metric {
        case .e1rm:
            return (s.bestE1rmWeightKg > 0 && s.bestE1rmReps > 0)
                ? "\(WeightFormatter.formatKg(s.bestE1rmWeightKg, unit: unit)) \(unit.label) × \(s.bestE1rmReps)" : nil
        case .top:
            return (s.topWeightKg > 0 && s.topWeightReps > 0)
                ? "\(WeightFormatter.formatKg(s.topWeightKg, unit: unit)) \(unit.label) × \(s.topWeightReps)" : nil
        case .volume:
            return "\(WeightFormatter.count(s.sets, "set")) · \(s.totalReps) reps"
        case .reps, .time:
            return WeightFormatter.count(s.sets, "set")
        }
    }

    private func repRecordText(_ r: RepRecord, metric: Metric, unit: WeightUnit) -> String {
        switch metric {
        case .e1rm:
            let est = r.e1rmKg.map { WeightFormatter.formatRoundedKg($0, unit: unit) } ?? "\(WeightFormatter.formatKg(r.weightKg, unit: unit)) \(unit.label)"
            return "\(est) (\(WeightFormatter.formatKg(r.weightKg, unit: unit)) × \(r.reps))"
        case .volume:
            return "\(WeightFormatter.formatVolume(r.volumeKg, unit: unit)) (\(WeightFormatter.formatKg(r.weightKg, unit: unit)) × \(r.reps))"
        default:
            return "\(WeightFormatter.formatKg(r.weightKg, unit: unit)) \(unit.label)"
        }
    }
}
